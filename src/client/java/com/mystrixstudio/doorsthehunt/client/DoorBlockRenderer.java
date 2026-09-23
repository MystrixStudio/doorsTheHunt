package com.mystrixstudio.doorsthehunt.client;

import com.mystrixstudio.doorsthehunt.block.entity.DoorMasterBlockEntity;
import com.mystrixstudio.doorsthehunt.door.DoorStructure;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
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

        // Bright cyan details use textures/block/puertilla_glowing.png.
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void render(DoorMasterBlockEntity entity, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light, int overlay) {
        // The Hunt hangars are intentionally very dark. Rendering the base atlas
        // with the normal block light made the whole 62x52 door appear black even
        // though the texture was loaded correctly. Keep the actual atlas visible
        // at full brightness; the _glowing layer and Veil lights still provide the
        // neon/emissive effect on top of it.
        super.render(entity, tickDelta, matrices, vertexConsumers,
                LightmapTextureManager.MAX_LIGHT_COORDINATE, overlay);
    }

    @Override
    protected void rotateBlock(Direction facing, MatrixStack matrices) {
        super.rotateBlock(facing, matrices);

        DoorMasterBlockEntity door = getAnimatable();
        if (door == null) return;

        DoorVeilLights.touch(door);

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
