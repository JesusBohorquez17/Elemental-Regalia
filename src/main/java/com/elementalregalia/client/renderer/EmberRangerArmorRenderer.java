package com.elementalregalia.client.renderer;

import com.elementalregalia.client.model.EmberRangerArmorModel;
import com.elementalregalia.set.ember.EmberRangerArmorItem;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * 3D GeckoLib 4 armor renderer for the Ember Ranger set with restrained ember-arrow and oil-flask glowmask.
 */
public class EmberRangerArmorRenderer extends GeoArmorRenderer<EmberRangerArmorItem> {
    private static final String HEAD_BONE = "armorHead";
    private static final String BODY_BONE = "armorBody";
    private static final String RIGHT_ARM_BONE = "armorRightArm";
    private static final String LEFT_ARM_BONE = "armorLeftArm";
    private static final String RIGHT_LEG_BONE = "armorRightLeg";
    private static final String LEFT_LEG_BONE = "armorLeftLeg";
    private static final String RIGHT_BOOT_BONE = "armorRightBoot";
    private static final String LEFT_BOOT_BONE = "armorLeftBoot";

    public EmberRangerArmorRenderer() {
        super(new EmberRangerArmorModel());
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    @Nullable
    public GeoBone getHeadBone(GeoModel<EmberRangerArmorItem> model) {
        return model.getBone(HEAD_BONE).orElse(null);
    }

    @Override
    @Nullable
    public GeoBone getBodyBone(GeoModel<EmberRangerArmorItem> model) {
        return model.getBone(BODY_BONE).orElse(null);
    }

    @Override
    @Nullable
    public GeoBone getRightArmBone(GeoModel<EmberRangerArmorItem> model) {
        return model.getBone(RIGHT_ARM_BONE).orElse(null);
    }

    @Override
    @Nullable
    public GeoBone getLeftArmBone(GeoModel<EmberRangerArmorItem> model) {
        return model.getBone(LEFT_ARM_BONE).orElse(null);
    }

    @Override
    @Nullable
    public GeoBone getRightLegBone(GeoModel<EmberRangerArmorItem> model) {
        return model.getBone(RIGHT_LEG_BONE).orElse(null);
    }

    @Override
    @Nullable
    public GeoBone getLeftLegBone(GeoModel<EmberRangerArmorItem> model) {
        return model.getBone(LEFT_LEG_BONE).orElse(null);
    }

    @Override
    @Nullable
    public GeoBone getRightBootBone(GeoModel<EmberRangerArmorItem> model) {
        return model.getBone(RIGHT_BOOT_BONE).orElse(null);
    }

    @Override
    @Nullable
    public GeoBone getLeftBootBone(GeoModel<EmberRangerArmorItem> model) {
        return model.getBone(LEFT_BOOT_BONE).orElse(null);
    }
}
