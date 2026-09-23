package com.mystrixstudio.doorsthehunt.door;

import com.mystrixstudio.doorsthehunt.block.entity.DoorMasterBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Shared server-authoritative interaction handler for the master and every
 * ghost block in a door multiblock.
 */
public final class DoorInteraction {
    private DoorInteraction() {}

    public static ActionResult use(World world, BlockPos masterPos, PlayerEntity player) {
        // Match vanilla/BetterDoors-style prediction: consume the client click,
        // but never change door state on the client.
        if (world.isClient) {
            return ActionResult.SUCCESS;
        }

        if (!(player instanceof ServerPlayerEntity serverPlayer)) {
            return ActionResult.PASS;
        }

        // Manual right-click control is deliberately limited to staff/creative.
        if (!serverPlayer.hasPermissionLevel(2) && !serverPlayer.isCreative()) {
            return ActionResult.PASS;
        }

        BlockEntity blockEntity = world.getBlockEntity(masterPos);
        if (!(blockEntity instanceof DoorMasterBlockEntity door) || door.getDoorId().isBlank()) {
            return ActionResult.PASS;
        }

        DoorRecord record = DoorManager.get(serverPlayer.getServer(), door.getDoorId());
        if (record == null) {
            serverPlayer.sendMessage(Text.literal("La puerta '" + door.getDoorId() + "' no está registrada."), true);
            return ActionResult.SUCCESS;
        }

        // Lock protects against accidental/manual interaction. OP commands remain
        // authoritative and can still open/close a locked door intentionally.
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
