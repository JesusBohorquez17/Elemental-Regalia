package com.elementalregalia.client.renderer;

import com.elementalregalia.client.model.TyphoonWhisperModel;
import com.elementalregalia.set.wind.TyphoonWhisperItem;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * 3D GeckoLib item renderer for the Typhoon Whisper katana,
 * featuring an emissive cyan edge and wind runes via {@link AutoGlowingGeoLayer}.
 */
public class TyphoonWhisperRenderer extends GeoItemRenderer<TyphoonWhisperItem> {
    public TyphoonWhisperRenderer() {
        super(new TyphoonWhisperModel());
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
