package com.elementalregalia.set.ember;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.core.combat.CombatStyle;
import com.elementalregalia.core.set.ElementalSet;
import com.elementalregalia.registry.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

/**
 * Set 3 — Atuendo del Montaraz de la Brasa (Ember Ranger).
 * Requires all 4 {@code ember_ranger_*} armor pieces plus {@code ember_recurve_bow}
 * for the full-set passive "Instinto de Brasa".
 */
public final class EmberRangerSet implements ElementalSet {
    public static final ResourceLocation ID = ElementalRegalia.id("ember_ranger");
    public static final EmberRangerSet INSTANCE = new EmberRangerSet();

    private EmberRangerSet() {
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public Item helmet() {
        return ModItems.EMBER_RANGER_HELMET;
    }

    @Override
    public Item chestplate() {
        return ModItems.EMBER_RANGER_CHESTPLATE;
    }

    @Override
    public Item leggings() {
        return ModItems.EMBER_RANGER_LEGGINGS;
    }

    @Override
    public Item boots() {
        return ModItems.EMBER_RANGER_BOOTS;
    }

    @Override
    public Item signatureWeapon() {
        return ModItems.EMBER_RECURVE_BOW;
    }

    @Override
    @Nullable
    public CombatStyle combatStyle() {
        return null;
    }
}
