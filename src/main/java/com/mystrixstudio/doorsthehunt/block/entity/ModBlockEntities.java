package com.mystrixstudio.doorsthehunt.block.entity;

import com.mystrixstudio.doorsthehunt.DoorsTheHunt;
import com.mystrixstudio.doorsthehunt.block.ModBlocks;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModBlockEntities {
    public static final BlockEntityType<DoorMasterBlockEntity> DOOR_MASTER = Registry.register(
            Registries.BLOCK_ENTITY_TYPE,
            DoorsTheHunt.id("door_master"),
            FabricBlockEntityTypeBuilder.create(DoorMasterBlockEntity::new, ModBlocks.DOOR_MASTER).build()
    );

    private ModBlockEntities() {}

    public static void register() {
        // Class loading performs registration.
    }
}
