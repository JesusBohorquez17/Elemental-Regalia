package com.elementalregalia.client.model;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.entity.vfx.WindSlashArcEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * GeckoLib 4 model definition for the 3D {@link WindSlashArcEntity} crescent VFX.
 */
public class WindSlashArcModel extends GeoModel<WindSlashArcEntity> {
    private static final ResourceLocation MODEL =
            ElementalRegalia.id("geo/entity/wind_slash_arc.geo.json");
    private static final ResourceLocation TEXTURE =
            ElementalRegalia.id("textures/entity/wind_slash_arc.png");
    private static final ResourceLocation ANIMATION =
            ElementalRegalia.id("animations/wind_slash_arc.animation.json");

    @Override
    public ResourceLocation getModelResource(WindSlashArcEntity animatable, GeoRenderer<WindSlashArcEntity> renderer) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(WindSlashArcEntity animatable, GeoRenderer<WindSlashArcEntity> renderer) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(WindSlashArcEntity animatable) {
        return ANIMATION;
    }
}
