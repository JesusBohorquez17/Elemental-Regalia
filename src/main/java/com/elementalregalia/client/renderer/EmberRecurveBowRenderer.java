package com.elementalregalia.client.renderer;

import com.elementalregalia.client.model.EmberRecurveBowModel;
import com.elementalregalia.set.ember.EmberRecurveBowItem;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * 3D GeckoLib item renderer for the Ember Recurve Bow (Colmillo de Ascua),
 * featuring emissive volcanic ember cracks, incandescent bowstring, and floating sparks
 * via {@link AutoGlowingGeoLayer}.
 */
public class EmberRecurveBowRenderer extends GeoItemRenderer<EmberRecurveBowItem> {
    public EmberRecurveBowRenderer() {
        super(new EmberRecurveBowModel());
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
