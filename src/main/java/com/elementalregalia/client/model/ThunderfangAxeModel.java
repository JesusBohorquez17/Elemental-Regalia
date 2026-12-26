package com.elementalregalia.client.model;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.set.storm.ThunderfangAxeItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * GeckoLib 4 model definition for the Thunderfang (Colmillo de Trueno) bearded greataxe.
 */
public class ThunderfangAxeModel extends GeoModel<ThunderfangAxeItem> {
    private static final ResourceLocation MODEL =
            ElementalRegalia.id("geo/item/thunderfang_axe.geo.json");
    private static final ResourceLocation TEXTURE =
            ElementalRegalia.id("textures/item/thunderfang_axe.png");
    private static final ResourceLocation ANIMATION =
            ElementalRegalia.id("animations/item/thunderfang_axe.animation.json");

    @Override
    public ResourceLocation getModelResource(ThunderfangAxeItem animatable, GeoRenderer<ThunderfangAxeItem> renderer) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(ThunderfangAxeItem animatable, GeoRenderer<ThunderfangAxeItem> renderer) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(ThunderfangAxeItem animatable) {
        return ANIMATION;
    }
}
