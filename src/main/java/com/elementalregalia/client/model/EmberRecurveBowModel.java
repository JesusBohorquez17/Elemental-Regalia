package com.elementalregalia.client.model;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.set.ember.EmberRecurveBowItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * GeckoLib 4 model definition for the Ember Recurve Bow (Colmillo de Ascua).
 */
public class EmberRecurveBowModel extends GeoModel<EmberRecurveBowItem> {
    private static final ResourceLocation MODEL =
            ElementalRegalia.id("geo/item/ember_recurve_bow.geo.json");
    private static final ResourceLocation TEXTURE =
            ElementalRegalia.id("textures/item/ember_recurve_bow.png");
    private static final ResourceLocation ANIMATION =
            ElementalRegalia.id("animations/item/ember_recurve_bow.animation.json");

    @Override
    public ResourceLocation getModelResource(EmberRecurveBowItem animatable, GeoRenderer<EmberRecurveBowItem> renderer) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(EmberRecurveBowItem animatable, GeoRenderer<EmberRecurveBowItem> renderer) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(EmberRecurveBowItem animatable) {
        return ANIMATION;
    }
}
