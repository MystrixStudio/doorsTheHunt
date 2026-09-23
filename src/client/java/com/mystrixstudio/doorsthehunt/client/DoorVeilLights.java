package com.mystrixstudio.doorsthehunt.client;

import com.mystrixstudio.doorsthehunt.DoorsTheHunt;
import com.mystrixstudio.doorsthehunt.block.DoorMasterBlock;
import com.mystrixstudio.doorsthehunt.block.entity.DoorMasterBlockEntity;
import com.mystrixstudio.doorsthehunt.door.DoorState;
import com.mystrixstudio.doorsthehunt.door.DoorStructure;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.light.data.PointLightData;
import foundry.veil.api.client.render.light.renderer.LightRenderHandle;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Dynamic client-only Veil lighting for Doors The Hunt.
 *
 * Design goals:
 * - max 12 lights for a huge 62x52 hangar door;
 * - never one light per ghost block;
 * - update once per game tick, never once per render frame;
 * - own/free only the handles created by this class;
 * - cyan/electric-blue spill matching the supplied atlas;
 * - animated brightness during OPENING/CLOSING.
 */
public final class DoorVeilLights {
    private static final Map<String, DoorLights> ACTIVE = new HashMap<>();

    private static final int MAX_LIGHTS = 12;
    private static final int MAX_ACTIVE_DOORS = 24;
    private static final long STALE_TICKS = 40L;
    private static final double MAX_LIGHT_DISTANCE = 192.0;
    private static final double MAX_LIGHT_DISTANCE_SQ = MAX_LIGHT_DISTANCE * MAX_LIGHT_DISTANCE;

    private static final float FRONT_OFFSET = 0.38F;
    private static final float MIN_RADIUS = 6.0F;
    private static final float MAX_RADIUS = 18.0F;

    private static boolean activationLogged;

    private DoorVeilLights() {}

    public static void register() {
        DoorsTheHunt.LOGGER.info(
                "Doors The Hunt Veil lighting registered: max {} lights/door, max {} active doors.",
                MAX_LIGHTS,
                MAX_ACTIVE_DOORS
        );

        ClientTickEvents.END_CLIENT_TICK.register(DoorVeilLights::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> freeAll());
    }

    /**
     * Called from the block-entity renderer. This method is deliberately cheap:
     * it marks the door as visible and only performs a light update once per
     * Minecraft tick.
     */
    public static void touch(DoorMasterBlockEntity door) {
        World world = door.getWorld();
        if (world == null || door.getDoorId().isBlank()) return;
        if (VeilRenderSystem.renderer() == null) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        Vec3d playerPos = client.player.getPos();
        Vec3d doorCenter = geometricCenter(door);

        if (playerPos.squaredDistanceTo(doorCenter) > MAX_LIGHT_DISTANCE_SQ) {
            removeDoor(world, door);
            return;
        }

        String dimension = world.getRegistryKey().getValue().toString();
        String key = key(dimension, door);

        DoorLights lights = ACTIVE.get(key);

        if (lights == null && ACTIVE.size() >= MAX_ACTIVE_DOORS) {
            // Existing entries are culled every client tick. Refuse to allocate
            // additional Veil lights until a slot becomes free.
            return;
        }

        if (lights == null || !lights.valid()) {
            if (lights != null) lights.free();

            lights = createLights(door, dimension);
            if (lights == null) return;

            ACTIVE.put(key, lights);

            if (!activationLogged) {
                activationLogged = true;
                DoorsTheHunt.LOGGER.info(
                        "Veil dynamic door lighting active. First door='{}', lights={}, radius={}..{} blocks.",
                        door.getDoorId(),
                        lights.handles.size(),
                        MIN_RADIUS,
                        MAX_RADIUS
                );
            }

            DoorsTheHunt.LOGGER.debug(
                    "Created {} Veil lights for door '{}' at {}",
                    lights.handles.size(),
                    door.getDoorId(),
                    door.getPos()
            );
        }

        long tick = world.getTime();
        lights.lastTouchedTick = tick;

        if (lights.lastUpdateTick != tick) {
            lights.lastUpdateTick = tick;
            lights.update(door, tick);
        }
    }

    private static DoorLights createLights(DoorMasterBlockEntity door, String dimension) {
        if (VeilRenderSystem.renderer() == null) return null;

        var renderer = VeilRenderSystem.renderer().getLightRenderer();
        List<LightRenderHandle<PointLightData>> handles = new ArrayList<>(MAX_LIGHTS);

        int lightCount = lightCount(door);
        Vec3d center = geometricCenter(door);

        for (int i = 0; i < lightCount; i++) {
            PointLightData data = new PointLightData()
                    .setBrightness(1.0F)
                    .setColor(0.04F, 0.78F, 1.0F)
                    .setPosition(center.x, center.y, center.z)
                    .setRadius(8.0F)
                    .setOcclusionEnabled(true);

            handles.add(renderer.addLight(data));
        }

        return new DoorLights(
                door.getDoorId(),
                dimension,
                door.getPos().toImmutable(),
                handles
        );
    }

    private static int lightCount(DoorMasterBlockEntity door) {
        int width = Math.max(1, door.getWidth());
        int height = Math.max(1, door.getHeight());
        int longest = Math.max(width, height);

        if (longest <= 10) return 4;
        if (longest <= 24) return 8;
        return MAX_LIGHTS;
    }

    private static void tick(MinecraftClient client) {
        if (ACTIVE.isEmpty()) return;

        Iterator<Map.Entry<String, DoorLights>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, DoorLights> entry = it.next();
            DoorLights lights = entry.getValue();

            boolean remove = client.world == null
                    || client.player == null
                    || !client.world.getRegistryKey().getValue().toString().equals(lights.dimension)
                    || client.world.getTime() - lights.lastTouchedTick > STALE_TICKS;

            DoorMasterBlockEntity door = null;

            if (!remove) {
                if (client.world.getBlockEntity(lights.masterPos) instanceof DoorMasterBlockEntity candidate
                        && lights.doorId.equals(candidate.getDoorId())) {
                    door = candidate;
                } else {
                    remove = true;
                }
            }

            if (!remove && door != null) {
                Vec3d center = geometricCenter(door);
                remove = client.player.getPos().squaredDistanceTo(center) > MAX_LIGHT_DISTANCE_SQ;
            }

            if (remove) {
                lights.free();
                it.remove();
            }
        }
    }

    private static void removeDoor(World world, DoorMasterBlockEntity door) {
        String key = key(world.getRegistryKey().getValue().toString(), door);
        DoorLights lights = ACTIVE.remove(key);

        if (lights != null) {
            lights.free();
        }
    }

    private static String key(String dimension, DoorMasterBlockEntity door) {
        return dimension + "|" + door.getDoorId() + "|" + door.getPos().asLong();
    }

    private static Vec3d geometricCenter(DoorMasterBlockEntity door) {
        Direction facing = facing(door);
        Direction right = DoorStructure.right(facing);

        int width = Math.max(1, door.getWidth());
        int height = Math.max(1, door.getHeight());
        int depth = Math.max(1, door.getDepth());

        double centerX = door.getPos().getX() + 0.5
                + right.getOffsetX() * DoorStructure.centerOffset(width)
                + facing.getOffsetX() * DoorStructure.centerOffset(depth);
        double centerY = door.getPos().getY() + Math.max(0.5, height * 0.5);
        double centerZ = door.getPos().getZ() + 0.5
                + right.getOffsetZ() * DoorStructure.centerOffset(width)
                + facing.getOffsetZ() * DoorStructure.centerOffset(depth);

        return new Vec3d(centerX, centerY, centerZ);
    }

    private static Direction facing(DoorMasterBlockEntity door) {
        return door.getCachedState().contains(DoorMasterBlock.FACING)
                ? door.getCachedState().get(DoorMasterBlock.FACING)
                : Direction.NORTH;
    }

    private static final class DoorLights {
        private final String doorId;
        private final String dimension;
        private final BlockPos masterPos;
        private final List<LightRenderHandle<PointLightData>> handles;

        private long lastTouchedTick;
        private long lastUpdateTick = Long.MIN_VALUE;

        private DoorLights(String doorId, String dimension, BlockPos masterPos,
                           List<LightRenderHandle<PointLightData>> handles) {
            this.doorId = doorId;
            this.dimension = dimension;
            this.masterPos = masterPos;
            this.handles = handles;
        }

        private boolean valid() {
            if (handles.isEmpty() || handles.size() > MAX_LIGHTS) return false;

            for (LightRenderHandle<PointLightData> handle : handles) {
                if (handle == null || !handle.isValid()) return false;
            }

            return true;
        }

        private void update(DoorMasterBlockEntity door, long worldTick) {
            Direction facing = facing(door);
            Direction right = DoorStructure.right(facing);

            int width = Math.max(1, door.getWidth());
            int height = Math.max(1, door.getHeight());
            int depth = Math.max(1, door.getDepth());

            double masterCenterX = masterPos.getX() + 0.5;
            double masterCenterZ = masterPos.getZ() + 0.5;

            double centerOffsetX = DoorStructure.centerOffset(width);
            double centerOffsetDepth = DoorStructure.centerOffset(depth);

            double centerX = masterCenterX
                    + right.getOffsetX() * centerOffsetX
                    + facing.getOffsetX() * centerOffsetDepth;
            double centerZ = masterCenterZ
                    + right.getOffsetZ() * centerOffsetX
                    + facing.getOffsetZ() * centerOffsetDepth;

            List<Sample> samples = samples(width, height, handles.size());
            float radius = radius(width, height);
            float brightness = brightness(door.getDoorState(), worldTick);

            for (int i = 0; i < handles.size(); i++) {
                LightRenderHandle<PointLightData> handle = handles.get(i);
                if (!handle.isValid()) continue;

                Sample sample = samples.get(i);

                double x = centerX
                        + right.getOffsetX() * sample.horizontal
                        + facing.getOffsetX() * FRONT_OFFSET;
                double y = masterPos.getY() + sample.vertical;
                double z = centerZ
                        + right.getOffsetZ() * sample.horizontal
                        + facing.getOffsetZ() * FRONT_OFFSET;

                Color color = color(i, door.getDoorState(), worldTick);

                handle.getLightData()
                        .setPosition(x, y, z)
                        .setColor(color.red, color.green, color.blue)
                        .setBrightness(brightness)
                        .setRadius(radius)
                        .setOcclusionEnabled(true);
            }
        }

        private static List<Sample> samples(int width, int height, int count) {
            List<Sample> result = new ArrayList<>(count);

            double halfWidth = Math.max(0.0, (width - 1) * 0.5);
            double low = Math.min(1.0, Math.max(0.5, height * 0.08));
            double mid = Math.max(1.0, height * 0.50);
            double high = Math.max(1.0, height - Math.max(0.65, height * 0.06));

            if (count <= 4) {
                result.add(new Sample(-halfWidth, low));
                result.add(new Sample(halfWidth, low));
                result.add(new Sample(-halfWidth, high));
                result.add(new Sample(halfWidth, high));
                return result;
            }

            // Side columns.
            result.add(new Sample(-halfWidth, low));
            result.add(new Sample(-halfWidth, mid));
            result.add(new Sample(-halfWidth, high));
            result.add(new Sample(halfWidth, low));
            result.add(new Sample(halfWidth, mid));
            result.add(new Sample(halfWidth, high));

            if (count <= 8) {
                result.add(new Sample(-halfWidth * 0.33, high));
                result.add(new Sample(halfWidth * 0.33, high));
                return result;
            }

            // Top rail.
            result.add(new Sample(-halfWidth * 0.55, high));
            result.add(new Sample(0.0, high));
            result.add(new Sample(halfWidth * 0.55, high));

            // Bottom rail.
            result.add(new Sample(-halfWidth * 0.55, low));
            result.add(new Sample(0.0, low));
            result.add(new Sample(halfWidth * 0.55, low));

            return result;
        }

        private static float radius(int width, int height) {
            float longest = Math.max(width, height);
            return Math.max(MIN_RADIUS, Math.min(MAX_RADIUS, longest / 4.25F));
        }

        private static float brightness(DoorState state, long tick) {
            double wave = (Math.sin(tick * 0.28) + 1.0) * 0.5;

            return switch (state) {
                case CLOSED -> 1.25F;
                case OPENING -> 1.60F + (float) wave * 0.30F;
                case OPEN -> 1.45F + (float) wave * 0.06F;
                case CLOSING -> 1.55F + (float) wave * 0.22F;
            };
        }

        private static Color color(int index, DoorState state, long tick) {
            boolean accent = index == 1 || index == 4 || index == 7 || index == 10;
            float pulse = (float) ((Math.sin((tick + index * 2L) * 0.22) + 1.0) * 0.5);

            if (accent) {
                return new Color(
                        0.16F + pulse * 0.08F,
                        0.46F + pulse * 0.12F,
                        1.00F
                );
            }

            float greenBoost = state == DoorState.OPENING ? 0.08F : 0.0F;
            return new Color(
                    0.035F,
                    Math.min(1.0F, 0.76F + greenBoost + pulse * 0.05F),
                    1.00F
            );
        }

        private void free() {
            for (LightRenderHandle<PointLightData> handle : handles) {
                try {
                    if (handle != null && handle.isValid()) {
                        handle.free();
                    }
                } catch (Throwable throwable) {
                    DoorsTheHunt.LOGGER.debug(
                            "Ignoring Veil light cleanup failure for door '{}'",
                            doorId,
                            throwable
                    );
                }
            }

            handles.clear();
        }
    }

    private record Sample(double horizontal, double vertical) {}
    private record Color(float red, float green, float blue) {}

    private static void freeAll() {
        for (DoorLights lights : ACTIVE.values()) {
            lights.free();
        }

        ACTIVE.clear();
    }
}
