package com.elementalregalia.client.renderer;

import com.elementalregalia.client.model.WindSlashArcModel;
import com.elementalregalia.entity.vfx.WindSlashArcEntity;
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
 * 1.21.4 GeckoLib renderer for {@link WindSlashArcEntity}:
 * - Uses {@link RenderType#entityTranslucentEmissive(ResourceLocation)} for full night brightness and clean alpha.
 * - Extracts all dynamic slash state inside {@link #extractRenderState} (strictly adhering to 1.21.4 render rules).
 * - Applies exact yaw, pitch, and slashType roll (0°, -38°, +38°, 90°) and 1.25x scale when {@code isBatto == true}.
 */
public class WindSlashArcRenderer extends GeoEntityRenderer<WindSlashArcEntity> {
    private static final float BATTO_SCALE = 1.25F;
    private static final float MIN_DYNAMIC_SCALE = 0.85F;
    private static final float MAX_DYNAMIC_SCALE = 1.18F;
    private static final float FADE_IN_END = 0.12F;
    private static final float FADE_OUT_START = 0.55F;

    private int extractedSlashType = WindSlashArcEntity.SLASH_HORIZONTAL;
    private float extractedYaw = 0.0F;
    private float extractedPitch = 0.0F;
    private boolean extractedBatto = false;
    private float extractedScale = 1.0F;
    private float extractedAlpha = 1.0F;

    public WindSlashArcRenderer(EntityRendererProvider.Context context) {
        super(context, new WindSlashArcModel());
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - (inv * inv * inv);
    }

    public static float resolveRollDegrees(int slashType) {
        return switch (slashType) {
            case WindSlashArcEntity.SLASH_DIAGONAL_DOWN -> -38.0F;
            case WindSlashArcEntity.SLASH_DIAGONAL_UP -> 38.0F;
            case WindSlashArcEntity.SLASH_VERTICAL -> 90.0F;
            default -> 0.0F;
        };
    }

    @Override
    public void extractRenderState(WindSlashArcEntity entity, EntityRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        this.extractedSlashType = entity.getSlashType();
        this.extractedYaw = entity.getSlashYaw();
        this.extractedPitch = entity.getSlashPitch();
        this.extractedBatto = entity.isBatto();

        int lifetime = Math.max(1, entity.getLifetimeTicks());
        float age = entity.tickCount + partialTick;
        float progress = Mth.clamp(age / lifetime, 0.0F, 1.0F);

        float baseScale = this.extractedBatto ? BATTO_SCALE : 1.0F;
        float dynamicScale = Mth.lerp(easeOutCubic(progress), MIN_DYNAMIC_SCALE, MAX_DYNAMIC_SCALE);
        this.extractedScale = baseScale * dynamicScale;
        this.scaleWidth = this.extractedScale;
        this.scaleHeight = this.extractedScale;

        if (progress < FADE_IN_END) {
            this.extractedAlpha = Mth.clamp(progress / FADE_IN_END, 0.0F, 1.0F);
        } else if (progress <= FADE_OUT_START) {
            this.extractedAlpha = 1.0F;
        } else {
            float fadeT = Mth.clamp((progress - FADE_OUT_START) / (1.0F - FADE_OUT_START), 0.0F, 1.0F);
            float remaining = 1.0F - fadeT;
            this.extractedAlpha = remaining * remaining;
        }
    }

    @Override
    public void preRender(
            PoseStack poseStack,
            WindSlashArcEntity animatable,
            BakedGeoModel model,
            @Nullable MultiBufferSource bufferSource,
            @Nullable VertexConsumer buffer,
            boolean isReRender,
            float partialTick,
            int packedLight,
            int packedOverlay,
            int renderColor
    ) {
        this.scaleWidth = this.extractedScale;
        this.scaleHeight = this.extractedScale;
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
            WindSlashArcEntity animatable,
            PoseStack poseStack,
            float ageInTicks,
            float rotationYaw,
            float partialTick,
            float nativeScale
    ) {
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - this.extractedYaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-this.extractedPitch));

        float rollDegrees = resolveRollDegrees(this.extractedSlashType);
        if (this.extractedSlashType == WindSlashArcEntity.SLASH_VERTICAL) {
            poseStack.mulPose(Axis.ZN.rotationDegrees(rollDegrees));
        } else {
            poseStack.mulPose(Axis.ZP.rotationDegrees(rollDegrees));
        }
    }

    @Override
    public RenderType getRenderType(
            WindSlashArcEntity animatable,
            ResourceLocation texture,
            @Nullable MultiBufferSource bufferSource,
            float partialTick
    ) {
        return RenderType.entityTranslucentEmissive(texture);
    }

    @Override
    public Color getRenderColor(WindSlashArcEntity animatable, float partialTick, int packedLight) {
        return Color.ofRGBA(1.0F, 1.0F, 1.0F, this.extractedAlpha);
    }

    @Override
    public int getPackedOverlay(WindSlashArcEntity animatable, float u, float partialTick) {
        return OverlayTexture.NO_OVERLAY;
    }

    @Override
    protected int getBlockLightLevel(WindSlashArcEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    protected int getSkyLightLevel(WindSlashArcEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    protected boolean affectedByCulling(WindSlashArcEntity entity) {
        return false;
    }
}
