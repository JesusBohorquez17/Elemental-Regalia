package com.elementalregalia.client.renderer;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.set.ember.EmberArrowEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.ArrowModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Crisp arrow renderer for {@link EmberArrowEntity} with an emissive orange-ember arrowhead pass.
 */
public class EmberArrowRenderer extends ArrowRenderer<EmberArrowEntity, EmberArrowRenderer.EmberArrowRenderState> {
    private static final ResourceLocation BASE_TEXTURE =
            ElementalRegalia.id("textures/entity/ember_arrow.png");
    private static final ResourceLocation GLOW_TEXTURE =
            ElementalRegalia.id("textures/entity/ember_arrow_glowmask.png");

    private final ArrowModel emissiveModel;

    public EmberArrowRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.emissiveModel = new ArrowModel(context.bakeLayer(ModelLayers.ARROW));
    }

    @Override
    public EmberArrowRenderState createRenderState() {
        return new EmberArrowRenderState();
    }

    @Override
    public void extractRenderState(EmberArrowEntity entity, EmberArrowRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.mode = entity.getMode();
        state.ignited = entity.isIgnited();
    }

    @Override
    protected ResourceLocation getTextureLocation(EmberArrowRenderState state) {
        return BASE_TEXTURE;
    }

    @Override
    public void render(EmberArrowRenderState state, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        super.render(state, poseStack, bufferSource, packedLight);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(state.yRot - 90.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(state.xRot));
        if (state.ignited || state.mode != EmberArrowEntity.Mode.QUICK) {
            poseStack.scale(1.04F, 1.04F, 1.04F);
        }
        VertexConsumer glowConsumer = bufferSource.getBuffer(RenderType.eyes(GLOW_TEXTURE));
        this.emissiveModel.setupAnim(state);
        this.emissiveModel.renderToBuffer(poseStack, glowConsumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    public static class EmberArrowRenderState extends ArrowRenderState {
        public EmberArrowEntity.Mode mode = EmberArrowEntity.Mode.QUICK;
        public boolean ignited = false;
    }
}
