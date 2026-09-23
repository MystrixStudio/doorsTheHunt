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
            if (!(client.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
            master = hit.getBlockPos().offset(hit.getSide());
            facing = client.player.getHorizontalFacing();
        } else {
            master = fixedPos;
            facing = fixedFacing;
        }

        boolean valid = true;
        for (DoorStructure.Part part : DoorStructure.parts(master, facing)) {
            if (!client.world.getBlockState(part.pos()).isAir() && !client.world.getBlockState(part.pos()).isReplaceable()) {
                if (!(mode == PreviewPayload.FIXED)) valid = false;
            }
        }

        client.player.sendMessage(Text.literal("[Doors] " + doorId + " | CENTRO " + master.getX() + " " + master.getY() + " " + master.getZ()
                + " | " + facing.asString().toUpperCase() + (mode == PreviewPayload.PLACEMENT ? (valid ? " | ✓ válido" : " | ✕ bloqueado") : "")), true);

        if ((tickCounter & 3) != 0) return;
        renderParticles(client.world, master, facing, mode == PreviewPayload.FIXED || valid);
    }

    private static void renderParticles(ClientWorld world, BlockPos master, Direction facing, boolean valid) {
        for (DoorStructure.Part part : DoorStructure.parts(master, facing)) {
            double x = part.pos().getX() + 0.5;
            double y = part.pos().getY() + 0.5;
            double z = part.pos().getZ() + 0.5;
            if (part.isMaster()) {
                world.addParticle(ParticleTypes.WITCH, x, y, z, 0, 0.02, 0);
            } else if (!valid && !world.getBlockState(part.pos()).isAir() && !world.getBlockState(part.pos()).isReplaceable()) {
                world.addParticle(ParticleTypes.ANGRY_VILLAGER, x, y, z, 0, 0, 0);
            } else {
                world.addParticle(ParticleTypes.END_ROD, x, y, z, 0, 0, 0);
            }
        }

        Direction forward = facing;
        for (int i = 1; i <= 3; i++) {
            world.addParticle(ParticleTypes.ELECTRIC_SPARK,
                    master.getX() + 0.5 + forward.getOffsetX() * (0.5 + i * 0.35),
                    master.getY() + 1.15,
                    master.getZ() + 0.5 + forward.getOffsetZ() * (0.5 + i * 0.35),
                    0, 0, 0);
        }
    }
}
