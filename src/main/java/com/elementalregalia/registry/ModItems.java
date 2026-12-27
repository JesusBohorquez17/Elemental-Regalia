package com.elementalregalia.registry;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.set.ember.EmberCoreItem;
import com.elementalregalia.set.ember.EmberRangerArmorItem;
import com.elementalregalia.set.ember.EmberRecurveBowItem;
import com.elementalregalia.set.storm.StormCoreItem;
import com.elementalregalia.set.storm.StormJarlArmorItem;
import com.elementalregalia.set.storm.ThunderfangAxeItem;
import com.elementalregalia.set.wind.GaleCoreItem;
import com.elementalregalia.set.wind.TyphoonWhisperItem;
import com.elementalregalia.set.wind.WindRoninArmorItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.equipment.ArmorType;

import java.util.function.Function;

/**
 * Central item registry using Minecraft 1.21.4 mandatory {@code Item.Properties#setId}.
 */
public final class ModItems {
    public static final Item WIND_RONIN_HELMET = register(
            "wind_ronin_helmet",
            props -> new WindRoninArmorItem(ModArmorMaterials.WIND_RONIN, ArmorType.HELMET, 0.0, props.rarity(Rarity.RARE))
    );

    public static final Item WIND_RONIN_CHESTPLATE = register(
            "wind_ronin_chestplate",
            props -> new WindRoninArmorItem(ModArmorMaterials.WIND_RONIN, ArmorType.CHESTPLATE, 0.0, props.rarity(Rarity.RARE))
    );

    public static final Item WIND_RONIN_LEGGINGS = register(
            "wind_ronin_leggings",
            props -> new WindRoninArmorItem(ModArmorMaterials.WIND_RONIN, ArmorType.LEGGINGS, 0.05, props.rarity(Rarity.RARE))
    );

    public static final Item WIND_RONIN_BOOTS = register(
            "wind_ronin_boots",
            props -> new WindRoninArmorItem(ModArmorMaterials.WIND_RONIN, ArmorType.BOOTS, 0.05, props.rarity(Rarity.RARE))
    );

    public static final Item TYPHOON_WHISPER = register(
            "typhoon_whisper",
            props -> new TyphoonWhisperItem(ModArmorMaterials.WIND_RONIN_KATANA, 6.5F, -2.1F, 0.5, props.rarity(Rarity.EPIC))
    );

    public static final Item GALE_CORE = register(
            "gale_core",
            props -> new GaleCoreItem(props.rarity(Rarity.RARE))
    );

    public static final Item STORM_JARL_HELMET = register(
            "storm_jarl_helmet",
            props -> new StormJarlArmorItem(ModArmorMaterials.STORM_JARL, ArmorType.HELMET, props.rarity(Rarity.RARE))
    );

    public static final Item STORM_JARL_CHESTPLATE = register(
            "storm_jarl_chestplate",
            props -> new StormJarlArmorItem(ModArmorMaterials.STORM_JARL, ArmorType.CHESTPLATE, props.rarity(Rarity.RARE))
    );

    public static final Item STORM_JARL_LEGGINGS = register(
            "storm_jarl_leggings",
            props -> new StormJarlArmorItem(ModArmorMaterials.STORM_JARL, ArmorType.LEGGINGS, props.rarity(Rarity.RARE))
    );

    public static final Item STORM_JARL_BOOTS = register(
            "storm_jarl_boots",
            props -> new StormJarlArmorItem(ModArmorMaterials.STORM_JARL, ArmorType.BOOTS, props.rarity(Rarity.RARE))
    );

    public static final Item THUNDERFANG_AXE = register(
            "thunderfang_axe",
            props -> new ThunderfangAxeItem(ModArmorMaterials.STORM_JARL_AXE, 9.0F, -3.0F, props.rarity(Rarity.EPIC))
    );

    public static final Item STORM_CORE = register(
            "storm_core",
            props -> new StormCoreItem(props.rarity(Rarity.RARE))
    );

    public static final Item EMBER_RANGER_HELMET = register(
            "ember_ranger_helmet",
            props -> new EmberRangerArmorItem(ModArmorMaterials.EMBER_RANGER, ArmorType.HELMET, props.rarity(Rarity.RARE))
    );

    public static final Item EMBER_RANGER_CHESTPLATE = register(
            "ember_ranger_chestplate",
            props -> new EmberRangerArmorItem(ModArmorMaterials.EMBER_RANGER, ArmorType.CHESTPLATE, props.rarity(Rarity.RARE))
    );

    public static final Item EMBER_RANGER_LEGGINGS = register(
            "ember_ranger_leggings",
            props -> new EmberRangerArmorItem(ModArmorMaterials.EMBER_RANGER, ArmorType.LEGGINGS, props.rarity(Rarity.RARE))
    );

    public static final Item EMBER_RANGER_BOOTS = register(
            "ember_ranger_boots",
            props -> new EmberRangerArmorItem(ModArmorMaterials.EMBER_RANGER, ArmorType.BOOTS, props.rarity(Rarity.RARE))
    );

    public static final Item EMBER_RECURVE_BOW = register(
            "ember_recurve_bow",
            props -> new EmberRecurveBowItem(props.durability(1650).enchantable(15).rarity(Rarity.EPIC))
    );

    public static final Item EMBER_CORE = register(
            "ember_core",
            props -> new EmberCoreItem(props.rarity(Rarity.RARE))
    );

    private ModItems() {
    }

    private static <T extends Item> T register(String id, Function<Item.Properties, T> factory) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ElementalRegalia.id(id));
        Item.Properties properties = new Item.Properties().setId(key);
        T item = factory.apply(properties);
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    public static void init() {
        ThunderfangAxeItem.registerReachAttribute(THUNDERFANG_AXE);
        ElementalRegalia.LOGGER.debug("Registered Elemental Regalia items.");
    }
}
