package com.elementalregalia.set.thunder;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.core.combat.CombatStyle;
import com.elementalregalia.core.set.ElementalSet;
import com.elementalregalia.registry.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/**
 * ElementalSet definition for the Storm Jarl (Armadura del Jarl de la Tormenta).
 */
public final class StormJarlSet implements ElementalSet {
    public static final ResourceLocation ID = ElementalRegalia.id("storm_jarl");
    public static final StormJarlSet INSTANCE = new StormJarlSet();

    private StormJarlSet() {
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public Item helmet() {
        return ModItems.STORM_JARL_HELMET;
    }

    @Override
    public Item chestplate() {
        return ModItems.STORM_JARL_CHESTPLATE;
    }

    @Override
    public Item leggings() {
        return ModItems.STORM_JARL_LEGGINGS;
    }

    @Override
    public Item boots() {
        return ModItems.STORM_JARL_BOOTS;
    }

    @Override
    public Item signatureWeapon() {
        return ModItems.THUNDERFANG_AXE;
    }

    @Override
    public CombatStyle combatStyle() {
        return BerserkerCombatStyle.INSTANCE;
    }

    @Override
    public void tickFullSetPassive(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            StormJarlMechanics.tickPlayer(serverPlayer);
        }
    }
}
