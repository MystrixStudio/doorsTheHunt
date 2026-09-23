package com.mystrixstudio.doorsthehunt.client;

import com.mystrixstudio.doorsthehunt.DoorsTheHunt;
import com.mystrixstudio.doorsthehunt.block.entity.DoorMasterBlockEntity;
import com.mystrixstudio.doorsthehunt.door.DoorStructure;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public final class DoorBlockRenderer extends GeoBlockRenderer<DoorMasterBlockEntity> {
    private static final float MODEL_BASE_WIDTH_BLOCKS = 7.0F;
    private static final float MODEL_BASE_HEIGHT_BLOCKS = 109.0F / 16.0F;
    private static final float MODEL_BASE_DEPTH_BLOCKS = 1.0F;

    private static boolean veilFailureLogged;

    public DoorBlockRenderer(BlockEntityRendererFactory.Context context) {
        super(new DoorGeoModel());

        // Uses textures/block/puertilla_glowing.png. The base texture still
        // renders independently, so a glow-layer failure cannot hide the door.
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public RenderLayer getRenderType(DoorMasterBlockEntity animatable, Identifier texture,
                                     @Nullable VertexConsumerProvider bufferSource,
                                     float tickDelta) {
        // Render the base material as emissive/no-lighting. The door lives in a
        // very dark hangar and the outside-facing normals were becoming almost
        // black even though the PNG itself was loaded correctly.
        //
        // This render layer is also no-cull in practice for the entity geometry,
        // so both sides of the thick GeckoLib cubes remain visible.
        return RenderLayer.getEntityTranslucentEmissive(texture);
    }

    @Override
    public void render(DoorMasterBlockEntity entity, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light, int overlay) {
        // Phase 2: the hangar is intentionally dark, so the full door atlas is
        // rendered at max light. This guarantees that the dark-blue metal panels
        // remain readable instead of collapsing into a black rectangle.
        super.render(
                entity,
                tickDelta,
                matrices,
                vertexConsumers,
                LightmapTextureManager.MAX_LIGHT_COORDINATE,
                overlay
        );
    }

    @Override
    protected void rotateBlock(Direction facing, MatrixStack matrices) {
        super.rotateBlock(facing, matrices);

        DoorMasterBlockEntity door = getAnimatable();
        if (door == null) return;

        // Veil is supplementary. Never let a Veil/API problem cancel the
        // GeckoLib base-texture render.
        try {
            DoorVeilLights.touch(door);
        } catch (Throwable throwable) {
            if (!veilFailureLogged) {
                veilFailureLogged = true;
                DoorsTheHunt.LOGGER.warn(
                        "Veil door lighting failed; continuing with base texture + GeckoLib glow.",
                        throwable
                );
            }
        }

        // Even dimensions such as 62 blocks have their geometric center half a
        // block away from the bottom-center-left master anchor.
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
        // Required for 62x52 (and larger) doors: the geometry extends far beyond
        // the single master block's vanilla block-entity bounding box.
        return true;
    }

    @Override
    public int getRenderDistance() {
        return 512;
    }
}
