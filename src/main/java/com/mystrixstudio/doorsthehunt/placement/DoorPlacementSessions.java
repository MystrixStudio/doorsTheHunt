package com.mystrixstudio.doorsthehunt.placement;

import com.mystrixstudio.doorsthehunt.door.DoorManager;
import com.mystrixstudio.doorsthehunt.door.DoorStructure;
import com.mystrixstudio.doorsthehunt.network.DoorNetworking;
import com.mystrixstudio.doorsthehunt.network.PreviewPayload;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DoorPlacementSessions {
    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

    private DoorPlacementSessions() {}

    public static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world.isClient || hand != Hand.MAIN_HAND || !(player instanceof ServerPlayerEntity serverPlayer)) {
                return ActionResult.PASS;
            }

            Session session = SESSIONS.get(player.getUuid());
            if (session == null) return ActionResult.PASS;

            if (!serverPlayer.hasPermissionLevel(2)) {
                cancel(serverPlayer);
                return ActionResult.FAIL;
            }

            BlockPos master = hit.getBlockPos().offset(hit.getSide());
            Direction facing = serverPlayer.getHorizontalFacing();

            DoorManager.OperationResult result = DoorManager.create(
                    serverPlayer.getServer(),
                    serverPlayer.getServerWorld(),
                    session.doorId(),
                    master,
                    facing,
                    session.width(),
                    session.height(),
                    session.depth(),
                    false
            );

            if (result.success()) cancel(serverPlayer);
            serverPlayer.sendMessage(Text.literal(result.message()), false);
            return ActionResult.SUCCESS;
        });

        ServerPlayConnectionEvents.DISCONNECT.register(
                (handler, server) -> SESSIONS.remove(handler.getPlayer().getUuid())
        );
    }

    public static DoorManager.OperationResult start(ServerPlayerEntity player, String doorId) {
        return start(player, doorId,
                DoorStructure.DEFAULT_WIDTH, DoorStructure.DEFAULT_HEIGHT, DoorStructure.DEFAULT_DEPTH);
    }

    public static DoorManager.OperationResult start(ServerPlayerEntity player, String doorId,
                                                    int width, int height, int depth) {
        if (!DoorManager.isValidId(doorId)) {
            return new DoorManager.OperationResult(false, "ID inválido.");
        }
        if (!DoorStructure.validDimensions(width, height, depth)) {
            return new DoorManager.OperationResult(false, "Dimensiones inválidas.");
        }
        if (DoorManager.get(player.getServer(), doorId) != null) {
            return new DoorManager.OperationResult(false, "Ya existe una puerta con ese ID.");
        }

        SESSIONS.put(player.getUuid(), new Session(doorId, width, height, depth));
        DoorNetworking.send(player, PreviewPayload.placement(doorId, width, height, depth));

        return new DoorManager.OperationResult(true,
                "Modo colocación iniciado para '" + doorId + "' | "
                        + width + "x" + height + "x" + depth
                        + ". Mira un bloque y haz click derecho para confirmar.");
    }

    public static void cancel(ServerPlayerEntity player) {
        SESSIONS.remove(player.getUuid());
        DoorNetworking.send(player, PreviewPayload.off());
    }

    public static boolean active(ServerPlayerEntity player) {
        return SESSIONS.containsKey(player.getUuid());
    }

    private record Session(String doorId, int width, int height, int depth) {}
}
