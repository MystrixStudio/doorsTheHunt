package com.mystrixstudio.doorsthehunt.door;

import com.mystrixstudio.doorsthehunt.block.entity.DoorMasterBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Shared server-authoritative interaction handler for the master and every
 * ghost block in a dynamic door multiblock.
 */
public final class DoorInteraction {
    private DoorInteraction() {}

    public static ActionResult use(World world, BlockPos clickedPos, PlayerEntity player) {
        if (world.isClient) {
            return ActionResult.SUCCESS;
        }

        if (!(player instanceof ServerPlayerEntity serverPlayer) || !(world instanceof ServerWorld serverWorld)) {
            return ActionResult.PASS;
        }

        if (!serverPlayer.hasPermissionLevel(2) && !serverPlayer.isCreative()) {
            return ActionResult.PASS;
        }

        DoorRecord record = DoorManager.findByPart(serverPlayer.getServer(), serverWorld, clickedPos);
        if (record == null) {
            return ActionResult.PASS;
        }

        BlockEntity blockEntity = serverWorld.getBlockEntity(record.masterPos());
        if (!(blockEntity instanceof DoorMasterBlockEntity door) || door.getDoorId().isBlank()) {
            serverPlayer.sendMessage(Text.literal("La puerta '" + record.id() + "' no tiene un master válido."), true);
            return ActionResult.SUCCESS;
        }

        if (record.locked()) {
            serverPlayer.sendMessage(Text.literal("Puerta '" + record.id() + "' bloqueada."), true);
            return ActionResult.SUCCESS;
        }

        DoorManager.OperationResult result = DoorManager.toggle(serverPlayer.getServer(), record.id());
        if (!result.success()) {
            serverPlayer.sendMessage(Text.literal(result.message()), true);
        }

        return ActionResult.SUCCESS;
    }
}
