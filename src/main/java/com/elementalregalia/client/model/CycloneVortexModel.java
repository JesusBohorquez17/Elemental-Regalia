package com.elementalregalia.client.model;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.entity.vfx.CycloneVortexEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * GeckoLib 4 model definition for the 3D {@link CycloneVortexEntity} spiraling wind funnel VFX.
 */
public class CycloneVortexModel extends GeoModel<CycloneVortexEntity> {
    private static final ResourceLocation MODEL =
            ElementalRegalia.id("geo/entity/cyclone_vortex.geo.json");
    private static final ResourceLocation TEXTURE =
            ElementalRegalia.id("textures/entity/cyclone_vortex.png");
    private static final ResourceLocation ANIMATION =
            ElementalRegalia.id("animations/cyclone_vortex.animation.json");

    @Override
    public ResourceLocation getModelResource(CycloneVortexEntity animatable, GeoRenderer<CycloneVortexEntity> renderer) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(CycloneVortexEntity animatable, GeoRenderer<CycloneVortexEntity> renderer) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(CycloneVortexEntity animatable) {
        return ANIMATION;
    }
}
