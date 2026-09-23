package com.mystrixstudio.doorsthehunt.client;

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
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Client-only Veil light manager for animated Doors The Hunt doors.
 *
 * Owns only the LightRenderHandle instances it creates. It never calls a
 * global Veil light free operation, so it can coexist with other Veil mods.
 */
public final class DoorVeilLights {
    private static final Map<String, DoorLights> ACTIVE = new HashMap<>();
    private static final float FRONT_OFFSET = 0.32F;

    private DoorVeilLights() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(DoorVeilLights::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> freeAll());
    }

    /**
     * Called by the door renderer while the master is active on the client.
     */
    public static void touch(DoorMasterBlockEntity door) {
        World world = door.getWorld();
        if (world == null || VeilRenderSystem.renderer() == null || door.getDoorId().isBlank()) return;

        String dimension = world.getRegistryKey().getValue().toString();
        String key = dimension + "|" + door.getDoorId() + "|" + door.getPos().asLong();

        DoorLights lights = ACTIVE.get(key);
        if (lights == null || !lights.valid()) {
            if (lights != null) lights.free();
            lights = createLights(door, dimension);
            if (lights == null) return;
            ACTIVE.put(key, lights);
        }

        lights.lastTouchedTick = world.getTime();
        lights.update(door);
    }

    private static DoorLights createLights(DoorMasterBlockEntity door, String dimension) {
        if (VeilRenderSystem.renderer() == null) return null;

        var renderer = VeilRenderSystem.renderer().getLightRenderer();
        List<LightRenderHandle<PointLightData>> handles = new ArrayList<>();

        // 12 lights are enough to make a 62x52 hangar door feel luminous
        // without turning every ghost block into a separate dynamic light.
        for (int i = 0; i < 12; i++) {
            PointLightData data = new PointLightData()
                    .setBrightness(1.0F)
                    .setColor(0.08F, 0.78F, 1.0F)
                    .setPosition(door.getPos().getX() + 0.5, door.getPos().getY() + 0.5, door.getPos().getZ() + 0.5)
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

    private static void tick(MinecraftClient client) {
        if (ACTIVE.isEmpty()) return;

        Iterator<Map.Entry<String, DoorLights>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, DoorLights> entry = it.next();
            DoorLights lights = entry.getValue();

            if (client.world == null
                    || !client.world.getRegistryKey().getValue().toString().equals(lights.dimension)
                    || !(client.world.getBlockEntity(lights.masterPos) instanceof DoorMasterBlockEntity door)
                    || !lights.doorId.equals(door.getDoorId())
                    || client.world.getTime() - lights.lastTouchedTick > 40L) {
                lights.free();
                it.remove();
            }
        }
    }

    private static void freeAll() {
        for (DoorLights lights : ACTIVE.values()) lights.free();
        ACTIVE.clear();
    }

    private static final class DoorLights {
        private final String doorId;
        private final String dimension;
        private final BlockPos masterPos;
        private final List<LightRenderHandle<PointLightData>> handles;
        private long lastTouchedTick;

        private DoorLights(String doorId, String dimension, BlockPos masterPos,
                           List<LightRenderHandle<PointLightData>> handles) {
            this.doorId = doorId;
            this.dimension = dimension;
            this.masterPos = masterPos;
            this.handles = handles;
            this.lastTouchedTick = 0L;
        }

        private boolean valid() {
            if (handles.size() != 12) return false;
            for (LightRenderHandle<PointLightData> handle : handles) {
                if (handle == null || !handle.isValid()) return false;
            }
            return true;
        }

        private void update(DoorMasterBlockEntity door) {
            Direction facing = door.getCachedState().contains(com.mystrixstudio.doorsthehunt.block.DoorMasterBlock.FACING)
                    ? door.getCachedState().get(com.mystrixstudio.doorsthehunt.block.DoorMasterBlock.FACING)
                    : Direction.NORTH;
            Direction right = DoorStructure.right(facing);

            int width = Math.max(1, door.getWidth());
            int height = Math.max(1, door.getHeight());
            int depth = Math.max(1, door.getDepth());

            double centerX = masterPos.getX() + 0.5
                    + right.getOffsetX() * DoorStructure.centerOffset(width)
                    + facing.getOffsetX() * DoorStructure.centerOffset(depth);
            double centerZ = masterPos.getZ() + 0.5
                    + right.getOffsetZ() * DoorStructure.centerOffset(width)
                    + facing.getOffsetZ() * DoorStructure.centerOffset(depth);

            double left = DoorStructure.minLocal(width);
            double rightEdge = DoorStructure.maxLocal(width);
            double bottom = 0.65;
            double middle = Math.max(1.0, height * 0.50);
            double top = Math.max(1.0, height - 0.65);

            double quarterA = DoorStructure.minLocal(width) + (width - 1) * 0.25;
            double quarterB = DoorStructure.minLocal(width) + (width - 1) * 0.50;
            double quarterC = DoorStructure.minLocal(width) + (width - 1) * 0.75;

            Sample[] samples = {
                    new Sample(left, bottom),
                    new Sample(left, middle),
                    new Sample(left, top),
                    new Sample(rightEdge, bottom),
                    new Sample(rightEdge, middle),
                    new Sample(rightEdge, top),
                    new Sample(quarterA, top),
                    new Sample(quarterB, top),
                    new Sample(quarterC, top),
                    new Sample(quarterA, bottom),
                    new Sample(quarterB, bottom),
                    new Sample(quarterC, bottom)
            };

            float size = Math.max(width, height);
            float radius = Math.max(6.0F, Math.min(18.0F, size / 5.0F));
            float brightness = brightness(door.getDoorState());

            for (int i = 0; i < handles.size(); i++) {
                LightRenderHandle<PointLightData> handle = handles.get(i);
                if (!handle.isValid()) continue;

                Sample sample = samples[i];
                double x = centerX
                        + right.getOffsetX() * (sample.localX - DoorStructure.centerOffset(width))
                        + facing.getOffsetX() * FRONT_OFFSET;
                double y = masterPos.getY() + sample.localY;
                double z = centerZ
                        + right.getOffsetZ() * (sample.localX - DoorStructure.centerOffset(width))
                        + facing.getOffsetZ() * FRONT_OFFSET;

                // Match the supplied door atlas: predominantly cyan/electric blue.
                // Two subtle violet-blue accents keep some depth without turning
                // the whole hangar magenta.
                boolean accent = i == 4 || i == 7;
                float red = accent ? 0.22F : 0.04F;
                float green = accent ? 0.52F : 0.78F;
                float blue = 1.00F;

                handle.getLightData()
                        .setPosition(x, y, z)
                        .setColor(red, green, blue)
                        .setBrightness(brightness)
                        .setRadius(radius)
                        .setOcclusionEnabled(true);
            }
        }

        private static float brightness(DoorState state) {
            return switch (state) {
                case CLOSED -> 1.35F;
                case OPENING -> 1.75F;
                case OPEN -> 1.50F;
                case CLOSING -> 1.65F;
            };
        }

        private void free() {
            for (LightRenderHandle<PointLightData> handle : handles) {
                try {
                    if (handle != null && handle.isValid()) handle.free();
                } catch (Throwable ignored) {
                    // Never let a Veil cleanup problem crash the client.
                }
            }
            handles.clear();
        }
    }

    private record Sample(double localX, double localY) {}
}
