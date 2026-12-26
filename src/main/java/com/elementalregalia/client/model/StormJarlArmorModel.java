package com.elementalregalia.client.model;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.set.storm.StormJarlArmorItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * GeckoLib 4 model definition for the Storm Jarl (Armadura del Jarl de la Tormenta) armor set.
 */
public class StormJarlArmorModel extends GeoModel<StormJarlArmorItem> {
    private static final ResourceLocation MODEL =
            ElementalRegalia.id("geo/armor/storm_jarl_armor.geo.json");
    private static final ResourceLocation TEXTURE =
            ElementalRegalia.id("textures/armor/storm_jarl_armor.png");
    private static final ResourceLocation ANIMATION =
            ElementalRegalia.id("animations/armor/storm_jarl_armor.animation.json");

    @Override
    public ResourceLocation getModelResource(StormJarlArmorItem animatable, GeoRenderer<StormJarlArmorItem> renderer) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(StormJarlArmorItem animatable, GeoRenderer<StormJarlArmorItem> renderer) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(StormJarlArmorItem animatable) {
        return ANIMATION;
    }
}
