package com.mystrixstudio.doorsthehunt.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

public final class DoorNetworking {
    private DoorNetworking() {}

    public static void registerCommon() {
        PayloadTypeRegistry.playS2C().register(PreviewPayload.ID, PreviewPayload.CODEC);

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity player = handler.getPlayer();
            if (!ServerPlayNetworking.canSend(player, PreviewPayload.ID)) {
                player.networkHandler.disconnect(Text.literal("Este servidor requiere Doors The Hunt 1.0.0 en el cliente."));
            }
        });
    }

    public static void send(ServerPlayerEntity player, PreviewPayload payload) {
        if (ServerPlayNetworking.canSend(player, PreviewPayload.ID)) {
            ServerPlayNetworking.send(player, payload);
        }
    }
}
