package com.mystrixstudio.doorsthehunt.client;

import com.mystrixstudio.doorsthehunt.DoorsTheHunt;
import com.mystrixstudio.doorsthehunt.block.entity.DoorMasterBlockEntity;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.model.GeoModel;

public final class DoorGeoModel extends GeoModel<DoorMasterBlockEntity> {
    @Override
    public Identifier getModelResource(DoorMasterBlockEntity animatable) {
        return DoorsTheHunt.id("geo/puertilla.geo.json");
    }

    @Override
    public Identifier getTextureResource(DoorMasterBlockEntity animatable) {
        return DoorsTheHunt.id("textures/block/puertilla.png");
    }

    @Override
    public Identifier getAnimationResource(DoorMasterBlockEntity animatable) {
        return DoorsTheHunt.id("animations/puertilla.animation.json");
    }
}
