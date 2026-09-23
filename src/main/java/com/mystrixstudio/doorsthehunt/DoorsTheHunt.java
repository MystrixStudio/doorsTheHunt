package com.mystrixstudio.doorsthehunt;

import com.mystrixstudio.doorsthehunt.block.ModBlocks;
import com.mystrixstudio.doorsthehunt.block.entity.ModBlockEntities;
import com.mystrixstudio.doorsthehunt.command.DoorCommands;
import com.mystrixstudio.doorsthehunt.network.DoorNetworking;
import com.mystrixstudio.doorsthehunt.placement.DoorPlacementSessions;\nimport com.mystrixstudio.doorsthehunt.sound.ModSounds;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DoorsTheHunt implements ModInitializer {
    public static final String MOD_ID = "doorsthehunt";
    public static final Logger LOGGER = LoggerFactory.getLogger("DoorsTheHunt");

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModBlocks.register();
        ModBlockEntities.register();\n        ModSounds.register();
        DoorNetworking.registerCommon();
        DoorCommands.register();
        DoorPlacementSessions.register();

        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
            if (!ModBlocks.isDoorPart(state)) return true;
            return player.hasPermissionLevel(2);
        });

        LOGGER.info("Doors The Hunt initialized.");
    }
}
