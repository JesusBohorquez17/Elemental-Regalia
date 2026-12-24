package com.elementalregalia.client.renderer;

import com.elementalregalia.client.model.WindRoninArmorModel;
import com.elementalregalia.client.state.WindRoninRenderContext;
import com.elementalregalia.set.wind.WindRoninArmorItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.EquipmentSlot;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * 3D GeckoLib 4 armor renderer for the Wind Ronin set with emissive cyan glowmask
 * and dynamic {@code katana_hilt_in_saya} visibility driven by extracted 1.21.4 {@code HumanoidRenderState}.
 */
public class WindRoninArmorRenderer extends GeoArmorRenderer<WindRoninArmorItem> {
    private static final String HEAD_BONE = "armorHead";
    private static final String BODY_BONE = "armorBody";
    private static final String RIGHT_ARM_BONE = "armorRightArm";
    private static final String LEFT_ARM_BONE = "armorLeftArm";
    private static final String RIGHT_LEG_BONE = "armorRightLeg";
    private static final String LEFT_LEG_BONE = "armorLeftLeg";
    private static final String RIGHT_BOOT_BONE = "armorRightBoot";
    private static final String LEFT_BOOT_BONE = "armorLeftBoot";
    private static final String SAYA_BONE = "katana_saya";
    private static final String HILT_IN_SAYA_BONE = "katana_hilt_in_saya";

    @Nullable
    private GeoBone katanaSaya;
    @Nullable
    private GeoBone katanaHiltInSaya;

    public WindRoninArmorRenderer() {
        super(new WindRoninArmorModel());
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    @Nullable
    public GeoBone getHeadBone(GeoModel<WindRoninArmorItem> model) {
        return model.getBone(HEAD_BONE).orElse(null);
    }

    @Override
    @Nullable
    public GeoBone getBodyBone(GeoModel<WindRoninArmorItem> model) {
        return model.getBone(BODY_BONE).orElse(null);
    }

    @Override
    @Nullable
    public GeoBone getRightArmBone(GeoModel<WindRoninArmorItem> model) {
        return model.getBone(RIGHT_ARM_BONE).orElse(null);
    }

    @Override
    @Nullable
    public GeoBone getLeftArmBone(GeoModel<WindRoninArmorItem> model) {
        return model.getBone(LEFT_ARM_BONE).orElse(null);
    }

    @Override
    @Nullable
    public GeoBone getRightLegBone(GeoModel<WindRoninArmorItem> model) {
        return model.getBone(RIGHT_LEG_BONE).orElse(null);
    }

    @Override
    @Nullable
    public GeoBone getLeftLegBone(GeoModel<WindRoninArmorItem> model) {
        return model.getBone(LEFT_LEG_BONE).orElse(null);
    }

    @Override
    @Nullable
    public GeoBone getRightBootBone(GeoModel<WindRoninArmorItem> model) {
        return model.getBone(RIGHT_BOOT_BONE).orElse(null);
    }

    @Override
    @Nullable
    public GeoBone getLeftBootBone(GeoModel<WindRoninArmorItem> model) {
        return model.getBone(LEFT_BOOT_BONE).orElse(null);
    }

    @Override
    protected void grabRelevantBones(BakedGeoModel bakedModel) {
        boolean modelChanged = this.lastModel != bakedModel;
        super.grabRelevantBones(bakedModel);
        if (modelChanged) {
            this.katanaSaya = bakedModel.getBone(SAYA_BONE).orElse(null);
            this.katanaHiltInSaya = bakedModel.getBone(HILT_IN_SAYA_BONE).orElse(null);
        }
    }

    @Override
    protected void applyBoneVisibilityBySlot(EquipmentSlot currentSlot) {
        super.applyBoneVisibilityBySlot(currentSlot);
        updateSayaHiltVisibility(currentSlot);
    }

    @Override
    public void preRender(
            PoseStack poseStack,
            WindRoninArmorItem animatable,
            BakedGeoModel model,
            MultiBufferSource bufferSource,
            VertexConsumer buffer,
            boolean isReRender,
            float partialTick,
            int packedLight,
            int packedOverlay,
            int renderColor
    ) {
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
        updateSayaHiltVisibility(this.getCurrentSlot());
    }

    private void updateSayaHiltVisibility(@Nullable EquipmentSlot slot) {
        boolean chestSlot = slot == EquipmentSlot.CHEST;
        GeoBone sayaBone = this.katanaSaya != null
                ? this.katanaSaya
                : this.getGeoModel().getBone(SAYA_BONE).orElse(null);
        GeoBone hiltBone = this.katanaHiltInSaya != null
                ? this.katanaHiltInSaya
                : this.getGeoModel().getBone(HILT_IN_SAYA_BONE).orElse(null);

        if (sayaBone != null) {
            sayaBone.setHidden(!chestSlot);
        }
        if (hiltBone != null) {
            boolean showHiltInSaya = chestSlot && shouldShowKatanaHiltInSaya();
            hiltBone.setHidden(!showHiltInSaya);
        }
    }

    /**
     * Shows {@code katana_hilt_in_saya} when the wearer does NOT hold {@code typhoon_whisper}
     * OR when {@code isSheathed == true}; hides it strictly when the katana is drawn in hand.
     * Reads exclusively from the extracted 1.21.4 {@code EntityRenderState}.
     */
    private boolean shouldShowKatanaHiltInSaya() {
        Boolean hideFromRenderState = WindRoninRenderContext.getHideKatanaHiltInSaya();
        if (hideFromRenderState != null) {
            return !hideFromRenderState;
        }
        return true;
    }
}
