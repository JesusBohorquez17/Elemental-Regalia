package com.elementalregalia.client.model;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.set.wind.WindRoninArmorItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * GeckoLib 4 model definition for the Wind Ronin (Atuendo del Ronin del Vendaval) armor set.
 */
public class WindRoninArmorModel extends GeoModel<WindRoninArmorItem> {
    private static final ResourceLocation MODEL =
            ElementalRegalia.id("geo/armor/wind_ronin_armor.geo.json");
    private static final ResourceLocation TEXTURE =
            ElementalRegalia.id("textures/armor/wind_ronin_armor.png");
    private static final ResourceLocation ANIMATION =
            ElementalRegalia.id("animations/wind_ronin_armor.animation.json");

    @Override
    public ResourceLocation getModelResource(WindRoninArmorItem animatable, GeoRenderer<WindRoninArmorItem> renderer) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(WindRoninArmorItem animatable, GeoRenderer<WindRoninArmorItem> renderer) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(WindRoninArmorItem animatable) {
        return ANIMATION;
    }
}
