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
    private static byte mode = PreviewPayload.OFF;
    private static String doorId = "";
    private static BlockPos fixedPos = BlockPos.ORIGIN;
    private static Direction fixedFacing = Direction.NORTH;
    private static int tickCounter;

    private ClientPreviewManager() {}

    public static void apply(PreviewPayload payload) {
        mode = payload.mode();
        doorId = payload.doorId();
        fixedPos = payload.pos();
        fixedFacing = payload.facing();
    }

    public static void tick(MinecraftClient client) {
        if (mode == PreviewPayload.OFF || client.world == null || client.player == null) return;
        tickCounter++;

        BlockPos master;
        Direction facing;

        if (mode == PreviewPayload.PLACEMENT) {
            if (!(client.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
                client.player.sendMessage(Text.literal("[Doors] " + doorId + " | apunta a un bloque para previsualizar"), true);
                return;
            }
            master = hit.getBlockPos().offset(hit.getSide());
            facing = client.player.getHorizontalFacing();
        } else {
            master = fixedPos;
            facing = fixedFacing;
        }

        int blocked = 0;
        for (DoorStructure.Part part : DoorStructure.parts(master, facing)) {
            if (mode == PreviewPayload.FIXED) continue;
            var state = client.world.getBlockState(part.pos());
            if (!state.isAir() && !state.isReplaceable()) blocked++;
        }

        boolean valid = mode == PreviewPayload.FIXED || blocked == 0;
        String status = mode == PreviewPayload.FIXED
                ? "PUERTA REGISTRADA"
                : valid ? "✓ ESPACIO VÁLIDO" : "✕ BLOQUEADO (" + blocked + ")";

        client.player.sendMessage(
                Text.literal("[Doors] " + doorId
                        + " | CENTRO/MASTER " + master.getX() + " " + master.getY() + " " + master.getZ()
                        + " | " + facing.asString().toUpperCase()
                        + " | 7x7x1"
                        + " | " + status),
                true
        );

        // Particle preview is client-only. Rendering every 4 ticks keeps it visible
        // without flooding the server or network with particles.
        if ((tickCounter & 3) != 0) return;
        renderPreview(client.world, master, facing, valid);
    }

    private static void renderPreview(ClientWorld world, BlockPos master, Direction facing, boolean valid) {
        for (DoorStructure.Part part : DoorStructure.parts(master, facing)) {
            BlockPos pos = part.pos();
            boolean blocked = mode == PreviewPayload.PLACEMENT
                    && !world.getBlockState(pos).isAir()
                    && !world.getBlockState(pos).isReplaceable();

            if (part.isMaster()) {
                renderMaster(world, pos);
                continue;
            }

            // Mark blockers anywhere in the volume.
            if (blocked) {
                world.addParticle(
                        ParticleTypes.ANGRY_VILLAGER,
                        pos.getX() + 0.5,
                        pos.getY() + 0.55,
                        pos.getZ() + 0.5,
                        0, 0, 0
                );
                continue;
            }

            // Draw the perimeter of the 7x7 ghost volume instead of filling all 48 cells.
            boolean perimeter = Math.abs(part.localX()) == DoorStructure.HALF_WIDTH
                    || part.localY() == 0
                    || part.localY() == DoorStructure.HEIGHT - 1;

            if (perimeter) {
                world.addParticle(
                        valid ? ParticleTypes.END_ROD : ParticleTypes.SMOKE,
                        pos.getX() + 0.5,
                        pos.getY() + 0.5,
                        pos.getZ() + 0.5,
                        0, 0, 0
                );
            }
        }

        renderCenterColumn(world, master);
        renderFacingArrow(world, master, facing);
    }

    private static void renderMaster(ClientWorld world, BlockPos master) {
        double x = master.getX() + 0.5;
        double y = master.getY() + 0.2;
        double z = master.getZ() + 0.5;

        // Purple cluster = exact bottom-center master block.
        world.addParticle(ParticleTypes.WITCH, x, y, z, 0, 0.02, 0);
        world.addParticle(ParticleTypes.WITCH, x + 0.22, y, z, 0, 0, 0);
        world.addParticle(ParticleTypes.WITCH, x - 0.22, y, z, 0, 0, 0);
        world.addParticle(ParticleTypes.WITCH, x, y, z + 0.22, 0, 0, 0);
        world.addParticle(ParticleTypes.WITCH, x, y, z - 0.22, 0, 0, 0);
    }

    private static void renderCenterColumn(ClientWorld world, BlockPos master) {
        double x = master.getX() + 0.5;
        double z = master.getZ() + 0.5;

        // Vertical guide makes the middle obvious even when looking from the side.
        for (int y = 0; y < DoorStructure.HEIGHT; y++) {
            world.addParticle(
                    ParticleTypes.WITCH,
                    x,
                    master.getY() + 0.5 + y,
                    z,
                    0, 0.005, 0
            );
        }
    }

    private static void renderFacingArrow(ClientWorld world, BlockPos master, Direction facing) {
        for (int i = 1; i <= 5; i++) {
            double distance = 0.45 + i * 0.30;
            world.addParticle(
                    ParticleTypes.ELECTRIC_SPARK,
                    master.getX() + 0.5 + facing.getOffsetX() * distance,
                    master.getY() + 1.15,
                    master.getZ() + 0.5 + facing.getOffsetZ() * distance,
                    0, 0, 0
            );
        }
    }
}
