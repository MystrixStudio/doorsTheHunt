package com.mystrixstudio.doorsthehunt.client;

import com.mystrixstudio.doorsthehunt.block.entity.DoorMasterBlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public final class DoorBlockRenderer extends GeoBlockRenderer<DoorMasterBlockEntity> {
    public DoorBlockRenderer(BlockEntityRendererFactory.Context context) {
        super(new DoorGeoModel());
    }

    @Override
    public int getRenderDistance() {
        return 256;
    }
}
