package com.elementalregalia.client.model;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.set.wind.TyphoonWhisperItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * GeckoLib 4 model definition for the Typhoon Whisper (Susurro de Tifon) katana.
 */
public class TyphoonWhisperModel extends GeoModel<TyphoonWhisperItem> {
    private static final ResourceLocation MODEL =
            ElementalRegalia.id("geo/item/typhoon_whisper.geo.json");
    private static final ResourceLocation TEXTURE =
            ElementalRegalia.id("textures/item/typhoon_whisper.png");
    private static final ResourceLocation ANIMATION =
            ElementalRegalia.id("animations/typhoon_whisper.animation.json");

    @Override
    public ResourceLocation getModelResource(TyphoonWhisperItem animatable, GeoRenderer<TyphoonWhisperItem> renderer) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(TyphoonWhisperItem animatable, GeoRenderer<TyphoonWhisperItem> renderer) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(TyphoonWhisperItem animatable) {
        return ANIMATION;
    }
}
