package com.elementalregalia.client.renderer;

import com.elementalregalia.client.model.CycloneVortexModel;
import com.elementalregalia.entity.vfx.CycloneVortexEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.object.Color;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * 1.21.4 GeckoLib renderer for {@link CycloneVortexEntity}:
 * - Uses {@link RenderType#entityTranslucentEmissive(ResourceLocation)} for full emissive brightness and clean alpha.
 * - Extracts charge scaling ({@code 0.85 + 0.15 * charges}), continuous age-driven spin, lift, opening,
 *   and smooth fade-in / fade-out inside {@link #extractRenderState}.
 */
public class CycloneVortexRenderer extends GeoEntityRenderer<CycloneVortexEntity> {
    private static final float FADE_IN_TICKS = 2.0F;
    private static final float FADE_OUT_TICKS = 6.0F;
    private static final float BASE_SPIN_DEG_PER_TICK = 8.0F;
    private static final float BURST_SPIN_DEGREES = 260.0F;
    private static final float DISSIPATION_LIFT_Y = 0.28F;
    private static final float DISSIPATION_OPEN_WIDTH = 0.16F;
    private static final float DISSIPATION_OPEN_HEIGHT = 0.06F;

    private float extractedScaleWidth = 1.0F;
    private float extractedScaleHeight = 1.0F;
    private float extractedSpinDegrees = 0.0F;
    private float extractedLiftY = 0.0F;
    private float extractedAlpha = 1.0F;

    public CycloneVortexRenderer(EntityRendererProvider.Context context) {
        super(context, new CycloneVortexModel());
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
    }

    private static float easeOutQuad(float t) {
        float inv = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - (inv * inv);
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - (inv * inv * inv);
    }

    @Override
    public void extractRenderState(CycloneVortexEntity entity, EntityRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        int charges = entity.getCharges();
        float baseScale = 0.85F + (0.15F * charges);

        int lifetime = Math.max(1, entity.getLifetimeTicks());
        float age = entity.tickCount + partialTick;
        float progress = Mth.clamp(age / lifetime, 0.0F, 1.0F);

        // Continuous Y spin driven by age: explosive initial angular velocity decelerating smoothly
        this.extractedSpinDegrees = (age * BASE_SPIN_DEG_PER_TICK) + (BURST_SPIN_DEGREES * easeOutCubic(progress));

        // Fade-in over first 2 ticks, progressive fade-out over last 6 ticks
        float fadeIn = Mth.clamp(age / FADE_IN_TICKS, 0.0F, 1.0F);
        float remainingTicks = Math.max(0.0F, lifetime - age);
        float fadeOutFraction = Mth.clamp(remainingTicks / FADE_OUT_TICKS, 0.0F, 1.0F);
        float fadeOut = fadeOutFraction * fadeOutFraction;
        this.extractedAlpha = Mth.clamp(fadeIn * fadeOut, 0.0F, 1.0F);

        // Smooth lift and slight opening during dissipation
        float dissipationProgress = 1.0F - fadeOutFraction;
        float dissipationEase = easeOutQuad(dissipationProgress);
        this.extractedLiftY = DISSIPATION_LIFT_Y * dissipationEase;
        this.extractedScaleWidth = baseScale * (1.0F + (DISSIPATION_OPEN_WIDTH * dissipationEase));
        this.extractedScaleHeight = baseScale * (1.0F + (DISSIPATION_OPEN_HEIGHT * dissipationEase));

        this.scaleWidth = this.extractedScaleWidth;
        this.scaleHeight = this.extractedScaleHeight;
    }

    @Override
    public void preRender(
            PoseStack poseStack,
            CycloneVortexEntity animatable,
            BakedGeoModel model,
            @Nullable MultiBufferSource bufferSource,
            @Nullable VertexConsumer buffer,
            boolean isReRender,
            float partialTick,
            int packedLight,
            int packedOverlay,
            int renderColor
    ) {
        this.scaleWidth = this.extractedScaleWidth;
        this.scaleHeight = this.extractedScaleHeight;
        super.preRender(
                poseStack,
                animatable,
                model,
                bufferSource,
                buffer,
                isReRender,
                partialTick,
                packedLight,
                packedOverlay,
                renderColor
        );
    }

    @Override
    protected void applyRotations(
            CycloneVortexEntity animatable,
            PoseStack poseStack,
            float ageInTicks,
            float rotationYaw,
            float partialTick,
            float nativeScale
    ) {
        super.applyRotations(animatable, poseStack, ageInTicks, rotationYaw, partialTick, nativeScale);
        poseStack.translate(0.0F, this.extractedLiftY, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(this.extractedSpinDegrees));
    }

    @Override
    public RenderType getRenderType(
            CycloneVortexEntity animatable,
            ResourceLocation texture,
            @Nullable MultiBufferSource bufferSource,
            float partialTick
    ) {
        return RenderType.entityTranslucentEmissive(texture);
    }

    @Override
    public Color getRenderColor(CycloneVortexEntity animatable, float partialTick, int packedLight) {
        return Color.ofRGBA(1.0F, 1.0F, 1.0F, this.extractedAlpha);
    }

    @Override
    public int getPackedOverlay(CycloneVortexEntity animatable, float u, float partialTick) {
        return OverlayTexture.NO_OVERLAY;
    }

    @Override
    protected int getBlockLightLevel(CycloneVortexEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    protected int getSkyLightLevel(CycloneVortexEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    protected boolean affectedByCulling(CycloneVortexEntity entity) {
        return false;
    }
}
