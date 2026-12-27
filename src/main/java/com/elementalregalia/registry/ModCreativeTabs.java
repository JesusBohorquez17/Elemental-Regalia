package com.elementalregalia.registry;

import com.elementalregalia.ElementalRegalia;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/**
 * Dedicated Creative Mode Tab for Elemental Regalia.
 */
public final class ModCreativeTabs {
    public static final ResourceKey<CreativeModeTab> ELEMENTAL_REGALIA_TAB_KEY =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, ElementalRegalia.id("main"));

    public static final CreativeModeTab ELEMENTAL_REGALIA_TAB = Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            ELEMENTAL_REGALIA_TAB_KEY,
            FabricItemGroup.builder()
                    .icon(() -> new ItemStack(ModItems.TYPHOON_WHISPER))
                    .title(Component.translatable("itemGroup.elemental_regalia.main"))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.WIND_RONIN_HELMET);
                        output.accept(ModItems.WIND_RONIN_CHESTPLATE);
                        output.accept(ModItems.WIND_RONIN_LEGGINGS);
                        output.accept(ModItems.WIND_RONIN_BOOTS);
                        output.accept(ModItems.TYPHOON_WHISPER);
                        output.accept(ModItems.GALE_CORE);
                        output.accept(ModItems.STORM_JARL_HELMET);
                        output.accept(ModItems.STORM_JARL_CHESTPLATE);
                        output.accept(ModItems.STORM_JARL_LEGGINGS);
                        output.accept(ModItems.STORM_JARL_BOOTS);
                        output.accept(ModItems.THUNDERFANG_AXE);
                        output.accept(ModItems.STORM_CORE);
                        output.accept(ModItems.EMBER_RANGER_HELMET);
                        output.accept(ModItems.EMBER_RANGER_CHESTPLATE);
                        output.accept(ModItems.EMBER_RANGER_LEGGINGS);
                        output.accept(ModItems.EMBER_RANGER_BOOTS);
                        output.accept(ModItems.EMBER_RECURVE_BOW);
                        output.accept(ModItems.EMBER_CORE);
                    })
                    .build()
    );

    private ModCreativeTabs() {
    }

    public static void init() {
        ElementalRegalia.LOGGER.debug("Registered Elemental Regalia creative tab.");
    }
}
