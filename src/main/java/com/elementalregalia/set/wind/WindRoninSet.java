package com.elementalregalia.set.wind;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.core.combat.CombatStyle;
import com.elementalregalia.core.combat.IaijutsuCombatStyle;
import com.elementalregalia.core.set.ElementalSet;
import com.elementalregalia.registry.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/**
 * ElementalSet definition for the Wind Ronin (Atuendo del Ronin del Vendaval).
 */
public final class WindRoninSet implements ElementalSet {
    public static final ResourceLocation ID = ElementalRegalia.id("wind_ronin");
    public static final WindRoninSet INSTANCE = new WindRoninSet();

    private WindRoninSet() {
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public Item helmet() {
        return ModItems.WIND_RONIN_HELMET;
    }

    @Override
    public Item chestplate() {
        return ModItems.WIND_RONIN_CHESTPLATE;
    }

    @Override
    public Item leggings() {
        return ModItems.WIND_RONIN_LEGGINGS;
    }

    @Override
    public Item boots() {
        return ModItems.WIND_RONIN_BOOTS;
    }

    @Override
    public Item signatureWeapon() {
        return ModItems.TYPHOON_WHISPER;
    }

    @Override
    public CombatStyle combatStyle() {
        return IaijutsuCombatStyle.INSTANCE;
    }

    @Override
    public void tickFullSetPassive(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            WindRoninMechanics.tickPlayer(serverPlayer);
        }
    }
}
