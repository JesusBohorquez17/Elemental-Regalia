package com.elementalregalia.core.set;

import com.elementalregalia.core.combat.CombatStyle;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/**
 * Contract for an Elemental Regalia armor + signature weapon set.
 * Equipping all 4 armor pieces unlocks the passive set bonus and enables
 * the signature weapon's active ability.
 */
public interface ElementalSet {
    ResourceLocation id();

    Item helmet();

    Item chestplate();

    Item leggings();

    Item boots();

    Item signatureWeapon();

    CombatStyle combatStyle();

    default boolean isFullSetEquipped(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.HEAD).is(helmet())
                && entity.getItemBySlot(EquipmentSlot.CHEST).is(chestplate())
                && entity.getItemBySlot(EquipmentSlot.LEGS).is(leggings())
                && entity.getItemBySlot(EquipmentSlot.FEET).is(boots());
    }

    default boolean isHoldingSignatureWeapon(LivingEntity entity) {
        return entity.getMainHandItem().is(signatureWeapon());
    }

    default boolean canUseActiveAbility(LivingEntity entity) {
        return isFullSetEquipped(entity) && isHoldingSignatureWeapon(entity);
    }

    default void tickFullSetPassive(Player player) {
        // Implemented by concrete elemental sets in gameplay milestones.
    }
}
