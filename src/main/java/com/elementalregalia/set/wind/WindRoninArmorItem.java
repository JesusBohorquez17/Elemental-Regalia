package com.elementalregalia.set.wind;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.registry.GeoRenderBridge;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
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
 * Armor piece for the Wind Ronin (Atuendo del Ronin del Vendaval) set.
 * Supports optional movement speed bonus (e.g., +5% on Hakama and Tabi)
 * and GeckoLib 4 3D armor rendering with animated kasa ribbons.
 */
public class WindRoninArmorItem extends ArmorItem implements GeoItem {
    private static final RawAnimation IDLE_RIBBONS =
            RawAnimation.begin().thenLoop("animation.wind_ronin_armor.idle");
    private static final RawAnimation MOVE_RIBBONS =
            RawAnimation.begin().thenLoop("animation.wind_ronin_armor.move");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final ArmorType armorType;
    private final DataComponentMap enhancedComponents;

    public WindRoninArmorItem(
            ArmorMaterial material,
            ArmorType type,
            double movementSpeedBonus,
            Item.Properties properties
    ) {
        super(material, type, properties);
        this.armorType = type;

        if (movementSpeedBonus > 0.0) {
            ItemAttributeModifiers baseModifiers = super.components()
                    .getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
            ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
            for (ItemAttributeModifiers.Entry entry : baseModifiers.modifiers()) {
                builder.add(entry.attribute(), entry.modifier(), entry.slot());
            }
            builder.add(
                    Attributes.MOVEMENT_SPEED,
                    new AttributeModifier(
                            ElementalRegalia.id("wind_ronin_speed_" + type.getName()),
                            movementSpeedBonus,
                            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
                    ),
                    EquipmentSlotGroup.bySlot(type.getSlot())
            );
            this.enhancedComponents = DataComponentMap.builder()
                    .addAll(super.components())
                    .set(DataComponents.ATTRIBUTE_MODIFIERS, builder.build())
                    .build();
        } else {
            this.enhancedComponents = null;
        }
    }

    public ArmorType getArmorType() {
        return armorType;
    }

    @Override
    public DataComponentMap components() {
        return enhancedComponents != null ? enhancedComponents : super.components();
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        GeoRenderBridge.accept(this, consumer);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "ribbon_controller", 6, state ->
                state.setAndContinue(state.isMoving() ? MOVE_RIBBONS : IDLE_RIBBONS)
        ));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
