package com.elementalregalia.registry;

import com.elementalregalia.ElementalRegalia;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

import java.util.Map;

/**
 * EquipmentAsset, ArmorMaterial, and ToolMaterial definitions for Elemental Regalia (1.21.4).
 */
public final class ModArmorMaterials {
    public static final TagKey<Item> REPAIRS_WIND_RONIN_ARMOR =
            TagKey.create(Registries.ITEM, ElementalRegalia.id("repairs_wind_ronin_armor"));

    public static final ResourceKey<EquipmentAsset> WIND_RONIN_ASSET =
            ResourceKey.create(EquipmentAssets.ROOT_ID, ElementalRegalia.id("wind_ronin"));

    /**
     * Atuendo del Ronin del Vendaval:
     * - Base durability: 33 (Helmet 363, Chestplate 528, Leggings 495, Boots 429)
     * - Total defense: 17 (3 + 7 + 5 + 2)
     * - Toughness: 1.0 per piece (4.0 total)
     * - Knockback resistance: 0.0
     * - Enchantability: 15
     */
    public static final ArmorMaterial WIND_RONIN = new ArmorMaterial(
            33,
            Map.of(
                    ArmorType.HELMET, 3,
                    ArmorType.CHESTPLATE, 7,
                    ArmorType.LEGGINGS, 5,
                    ArmorType.BOOTS, 2
            ),
            15,
            SoundEvents.ARMOR_EQUIP_DIAMOND,
            1.0F,
            0.0F,
            REPAIRS_WIND_RONIN_ARMOR,
            WIND_RONIN_ASSET
    );

    /**
     * ToolMaterial for Typhoon Whisper katana (1650 durability, 15 enchantability).
     */
    public static final ToolMaterial WIND_RONIN_KATANA = new ToolMaterial(
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL,
            1650,
            8.0F,
            0.0F,
            15,
            REPAIRS_WIND_RONIN_ARMOR
    );

    public static final TagKey<Item> REPAIRS_STORM_JARL_ARMOR =
            TagKey.create(Registries.ITEM, ElementalRegalia.id("repairs_storm_jarl_armor"));

    public static final ResourceKey<EquipmentAsset> STORM_JARL_ASSET =
            ResourceKey.create(EquipmentAssets.ROOT_ID, ElementalRegalia.id("storm_jarl"));

    /**
     * Armadura del Jarl de la Tormenta:
     * - Base durability: 37 (Helmet 407, Chestplate 592, Leggings 555, Boots 481)
     * - Total defense: 20 (3 + 8 + 6 + 3)
     * - Toughness: 2.0 per piece (8.0 total)
     * - Knockback resistance: 0.1 per piece (0.4 base)
     * - Enchantability: 15
     */
    public static final ArmorMaterial STORM_JARL = new ArmorMaterial(
            37,
            Map.of(
                    ArmorType.HELMET, 3,
                    ArmorType.CHESTPLATE, 8,
                    ArmorType.LEGGINGS, 6,
                    ArmorType.BOOTS, 3
            ),
            15,
            SoundEvents.ARMOR_EQUIP_NETHERITE,
            2.0F,
            0.1F,
            REPAIRS_STORM_JARL_ARMOR,
            STORM_JARL_ASSET
    );

    /**
     * ToolMaterial for Thunderfang bearded greataxe (1850 durability, 15 enchantability).
     */
    public static final ToolMaterial STORM_JARL_AXE = new ToolMaterial(
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL,
            1850,
            8.0F,
            0.0F,
            15,
            REPAIRS_STORM_JARL_ARMOR
    );

    public static final TagKey<Item> REPAIRS_EMBER_RANGER_ARMOR =
            TagKey.create(Registries.ITEM, ElementalRegalia.id("repairs_ember_ranger_armor"));

    public static final ResourceKey<EquipmentAsset> EMBER_RANGER_ASSET =
            ResourceKey.create(EquipmentAssets.ROOT_ID, ElementalRegalia.id("ember_ranger"));

    /**
     * Atuendo del Montaraz de la Brasa:
     * - Base durability: 33 (Helmet 363, Chestplate 528, Leggings 495, Boots 429)
     * - Total defense: 16 (3 + 6 + 5 + 2)
     * - Toughness: 1.0 per piece (4.0 total)
     * - Knockback resistance: 0.0
     * - Enchantability: 15
     */
    public static final ArmorMaterial EMBER_RANGER = new ArmorMaterial(
            33,
            Map.of(
                    ArmorType.HELMET, 3,
                    ArmorType.CHESTPLATE, 6,
                    ArmorType.LEGGINGS, 5,
                    ArmorType.BOOTS, 2
            ),
            15,
            SoundEvents.ARMOR_EQUIP_LEATHER,
            1.0F,
            0.0F,
            REPAIRS_EMBER_RANGER_ARMOR,
            EMBER_RANGER_ASSET
    );

    private ModArmorMaterials() {
    }

    public static void init() {
        ElementalRegalia.LOGGER.debug("Loaded Elemental Regalia armor and tool materials.");
    }
}
