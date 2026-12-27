package com.elementalregalia.client.model;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.set.ember.EmberRangerArmorItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * GeckoLib 4 model definition for the Ember Ranger (Atuendo del Montaraz de la Brasa) armor set.
 */
public class EmberRangerArmorModel extends GeoModel<EmberRangerArmorItem> {
    private static final ResourceLocation MODEL =
            ElementalRegalia.id("geo/armor/ember_ranger_armor.geo.json");
    private static final ResourceLocation TEXTURE =
            ElementalRegalia.id("textures/armor/ember_ranger_armor.png");
    private static final ResourceLocation ANIMATION =
            ElementalRegalia.id("animations/armor/ember_ranger_armor.animation.json");

    @Override
    public ResourceLocation getModelResource(EmberRangerArmorItem animatable, GeoRenderer<EmberRangerArmorItem> renderer) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(EmberRangerArmorItem animatable, GeoRenderer<EmberRangerArmorItem> renderer) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(EmberRangerArmorItem animatable) {
        return ANIMATION;
    }
}
