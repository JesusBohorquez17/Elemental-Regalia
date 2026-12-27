package com.elementalregalia.set.ember;

import com.elementalregalia.registry.GeoRenderBridge;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;

/**
 * Armor piece for the Ember Ranger (Atuendo del Montaraz de la Brasa) set
 * with GeckoLib 4.8.5 3D armor rendering and animated tattered half-cape.
 */
public class EmberRangerArmorItem extends ArmorItem implements GeoItem {
    private static final RawAnimation IDLE_ANIM =
            RawAnimation.begin().thenLoop("animation.ember_ranger_armor.idle");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final ArmorType armorType;

    public EmberRangerArmorItem(ArmorMaterial material, ArmorType type, Properties properties) {
        super(material, type, properties);
        this.armorType = type;
    }

    public ArmorType getArmorType() {
        return armorType;
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        GeoRenderBridge.accept(this, consumer);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "cape_controller", 6, state ->
                state.setAndContinue(IDLE_ANIM)
        ));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
