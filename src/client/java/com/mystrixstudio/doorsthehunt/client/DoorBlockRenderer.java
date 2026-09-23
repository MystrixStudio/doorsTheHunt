package com.mystrixstudio.doorsthehunt.client;

import com.mystrixstudio.doorsthehunt.block.entity.DoorMasterBlockEntity;
import com.mystrixstudio.doorsthehunt.door.DoorStructure;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Direction;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public final class DoorBlockRenderer extends GeoBlockRenderer<DoorMasterBlockEntity> {
    private static final float MODEL_BASE_WIDTH_BLOCKS = 7.0F;
    private static final float MODEL_BASE_HEIGHT_BLOCKS = 109.0F / 16.0F;
    private static final float MODEL_BASE_DEPTH_BLOCKS = 1.0F;

    public DoorBlockRenderer(BlockEntityRendererFactory.Context context) {
        super(new DoorGeoModel());

        // Makes the cyan neon strips self-emissive using
        // textures/block/puertilla_glowing.png.
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    protected void rotateBlock(Direction facing, MatrixStack matrices) {
        super.rotateBlock(facing, matrices);

        DoorMasterBlockEntity door = getAnimatable();
        if (door == null) return;

        // Keep Veil lights alive and synchronized with this rendered door.
        DoorVeilLights.touch(door);

        // Even dimensions have their geometric center half a block away from the
        // bottom-center-left anchor used by the multiblock.
        matrices.translate(
                DoorStructure.centerOffset(door.getWidth()),
                0.0,
                DoorStructure.centerOffset(door.getDepth())
        );

        float scaleX = door.getWidth() / MODEL_BASE_WIDTH_BLOCKS;
        float scaleY = door.getHeight() / MODEL_BASE_HEIGHT_BLOCKS;
        float scaleZ = door.getDepth() / MODEL_BASE_DEPTH_BLOCKS;
        matrices.scale(scaleX, scaleY, scaleZ);
    }

    @Override
    public boolean rendersOutsideBoundingBox(DoorMasterBlockEntity blockEntity) {
        return true;
    }

    @Override
    public int getRenderDistance() {
        return 512;
    }
}
