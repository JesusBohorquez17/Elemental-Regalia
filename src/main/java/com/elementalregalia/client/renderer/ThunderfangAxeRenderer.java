package com.elementalregalia.client.renderer;

import com.elementalregalia.client.model.ThunderfangAxeModel;
import com.elementalregalia.set.storm.ThunderfangAxeItem;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * 3D GeckoLib item renderer for the Thunderfang bearded greataxe,
 * featuring emissive golden-amber runic cracks via {@link AutoGlowingGeoLayer}.
 */
public class ThunderfangAxeRenderer extends GeoItemRenderer<ThunderfangAxeItem> {
    public ThunderfangAxeRenderer() {
        super(new ThunderfangAxeModel());
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
