package com.mystrixstudio.doorsthehunt.client;

import com.mystrixstudio.doorsthehunt.door.DoorStructure;
import com.mystrixstudio.doorsthehunt.network.PreviewPayload;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

public final class ClientPreviewManager {
    private static final int MAX_BLOCKER_PARTICLES = 128;
    private static final int MAX_PERIMETER_PARTICLES = 320;

    private static byte mode = PreviewPayload.OFF;
    private static String doorId = "";
    private static BlockPos fixedPos = BlockPos.ORIGIN;
    private static Direction fixedFacing = Direction.NORTH;
    private static int width = DoorStructure.DEFAULT_WIDTH;
    private static int height = DoorStructure.DEFAULT_HEIGHT;
    private static int depth = DoorStructure.DEFAULT_DEPTH;
    private static int tickCounter;

    private ClientPreviewManager() {}

    public static void apply(PreviewPayload payload) {
        mode = payload.mode();
        doorId = payload.doorId();
        fixedPos = payload.pos();
        fixedFacing = payload.facing();
        width = payload.width();
        height = payload.height();
        depth = payload.depth();
    }

    public static void tick(MinecraftClient client) {
        if (mode == PreviewPayload.OFF || client.world == null || client.player == null) return;
        tickCounter++;

        BlockPos master;
        Direction facing;

        if (mode == PreviewPayload.PLACEMENT) {
            if (!(client.crosshairTarget instanceof BlockHitResult hit)
                    || hit.getType() != HitResult.Type.BLOCK) {
                client.player.sendMessage(
                        Text.literal("[Doors] " + doorId + " | apunta a un bloque para previsualizar"),
                        true
                );
                return;
            }

            master = hit.getBlockPos().offset(hit.getSide());
            facing = client.player.getHorizontalFacing();
        } else {
            master = fixedPos;
            facing = fixedFacing;
        }

        int blocked = 0;
        if (mode == PreviewPayload.PLACEMENT) {
            for (DoorStructure.Part part : DoorStructure.parts(master, facing, width, height, depth)) {
                var state = client.world.getBlockState(part.pos());
                if (!state.isAir() && !state.isReplaceable()) blocked++;
            }
        }

        boolean valid = mode == PreviewPayload.FIXED || blocked == 0;
        String status = mode == PreviewPayload.FIXED
                ? "PUERTA REGISTRADA"
                : valid ? "✓ ESPACIO VÁLIDO" : "✕ BLOQUEADO (" + blocked + ")";

        String centerHint = (width & 1) == 0 || (depth & 1) == 0
                ? " | centro geométrico entre bloques"
                : "";

        client.player.sendMessage(
                Text.literal("[Doors] " + doorId
                        + " | ANCLA " + master.getX() + " " + master.getY() + " " + master.getZ()
                        + " | " + facing.asString().toUpperCase()
                        + " | " + width + "x" + height + "x" + depth
                        + centerHint
                        + " | " + status),
                true
        );

        if ((tickCounter & 3) != 0) return;
        renderPreview(client.world, master, facing, valid);
    }

    private static void renderPreview(ClientWorld world, BlockPos master, Direction facing, boolean valid) {
        int blockerParticles = 0;
        int perimeterParticles = 0;

        for (DoorStructure.Part part : DoorStructure.parts(master, facing, width, height, depth)) {
            BlockPos pos = part.pos();

            if (part.isMaster()) {
                renderMaster(world, pos);
                continue;
            }

            boolean blocked = mode == PreviewPayload.PLACEMENT
                    && !world.getBlockState(pos).isAir()
                    && !world.getBlockState(pos).isReplaceable();

            if (blocked && blockerParticles < MAX_BLOCKER_PARTICLES) {
                world.addParticle(
                        ParticleTypes.ANGRY_VILLAGER,
                        pos.getX() + 0.5,
                        pos.getY() + 0.55,
                        pos.getZ() + 0.5,
                        0, 0, 0
                );
                blockerParticles++;
                continue;
            }

            if (part.isPerimeter(width, height, depth)
                    && perimeterParticles < MAX_PERIMETER_PARTICLES) {
                world.addParticle(
                        valid ? ParticleTypes.END_ROD : ParticleTypes.SMOKE,
                        pos.getX() + 0.5,
                        pos.getY() + 0.5,
                        pos.getZ() + 0.5,
                        0, 0, 0
                );
                perimeterParticles++;
            }
        }

        renderGeometricCenter(world, master, facing);
        renderFacingArrow(world, master, facing);
    }

    private static void renderMaster(ClientWorld world, BlockPos master) {
        double x = master.getX() + 0.5;
        double y = master.getY() + 0.2;
        double z = master.getZ() + 0.5;

        world.addParticle(ParticleTypes.WITCH, x, y, z, 0, 0.02, 0);
        world.addParticle(ParticleTypes.WITCH, x + 0.22, y, z, 0, 0, 0);
        world.addParticle(ParticleTypes.WITCH, x - 0.22, y, z, 0, 0, 0);
        world.addParticle(ParticleTypes.WITCH, x, y, z + 0.22, 0, 0, 0);
        world.addParticle(ParticleTypes.WITCH, x, y, z - 0.22, 0, 0, 0);
    }

    private static void renderGeometricCenter(ClientWorld world, BlockPos master, Direction facing) {
        Direction right = DoorStructure.right(facing);
        double lateralOffset = DoorStructure.centerOffset(width);
        double depthOffset = DoorStructure.centerOffset(depth);

        double x = master.getX() + 0.5
                + right.getOffsetX() * lateralOffset
                + facing.getOffsetX() * depthOffset;
        double z = master.getZ() + 0.5
                + right.getOffsetZ() * lateralOffset
                + facing.getOffsetZ() * depthOffset;

        int step = Math.max(1, height / 64);
        for (int y = 0; y < height; y += step) {
            world.addParticle(
                    ParticleTypes.END_ROD,
                    x,
                    master.getY() + 0.5 + y,
                    z,
                    0, 0.002, 0
            );
        }
    }

    private static void renderFacingArrow(ClientWorld world, BlockPos master, Direction facing) {
        Direction right = DoorStructure.right(facing);
        double lateralOffset = DoorStructure.centerOffset(width);
        double depthOffset = DoorStructure.centerOffset(depth);

        double centerX = master.getX() + 0.5
                + right.getOffsetX() * lateralOffset
                + facing.getOffsetX() * depthOffset;
        double centerZ = master.getZ() + 0.5
                + right.getOffsetZ() * lateralOffset
                + facing.getOffsetZ() * depthOffset;

        for (int i = 1; i <= 5; i++) {
            double distance = 0.45 + i * 0.30;
            world.addParticle(
                    ParticleTypes.ELECTRIC_SPARK,
                    centerX + facing.getOffsetX() * distance,
                    master.getY() + 1.15,
                    centerZ + facing.getOffsetZ() * distance,
                    0, 0, 0
            );
        }
    }
}
