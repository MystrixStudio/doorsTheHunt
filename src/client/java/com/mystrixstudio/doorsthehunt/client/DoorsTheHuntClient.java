package com.mystrixstudio.doorsthehunt.client;

import com.mystrixstudio.doorsthehunt.block.entity.ModBlockEntities;
import com.mystrixstudio.doorsthehunt.network.PreviewPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;

public final class DoorsTheHuntClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRendererFactories.register(ModBlockEntities.DOOR_MASTER, DoorBlockRenderer::new);
        DoorTextureDiagnostics.register();
        DoorVeilLights.register();
        ClientTickEvents.END_CLIENT_TICK.register(ClientPreviewManager::tick);
        ClientPlayNetworking.registerGlobalReceiver(PreviewPayload.ID, (payload, context) ->
                context.client().execute(() -> ClientPreviewManager.apply(payload)));
    }
}
