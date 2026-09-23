package com.mystrixstudio.doorsthehunt.block;

import com.mystrixstudio.doorsthehunt.DoorsTheHunt;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModBlocks {
    public static final DoorMasterBlock DOOR_MASTER = Registry.register(
            Registries.BLOCK,
            DoorsTheHunt.id("door_master"),
            new DoorMasterBlock(AbstractBlock.Settings.create()
                    .strength(-1.0F, 3_600_000.0F)
                    .nonOpaque()
                    .dropsNothing())
    );

    public static final DoorGhostBlock DOOR_GHOST = Registry.register(
            Registries.BLOCK,
            DoorsTheHunt.id("door_ghost"),
            new DoorGhostBlock(AbstractBlock.Settings.create()
                    .strength(-1.0F, 3_600_000.0F)
                    .nonOpaque()
                    .dropsNothing())
    );

    private ModBlocks() {}

    public static void register() {
        // Class loading performs registration.
    }

    public static boolean isDoorPart(BlockState state) {
        return state.isOf(DOOR_MASTER) || state.isOf(DOOR_GHOST);
    }
}
