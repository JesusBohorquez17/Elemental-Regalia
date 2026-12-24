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

    private ModArmorMaterials() {
    }

    public static void init() {
        ElementalRegalia.LOGGER.debug("Loaded Elemental Regalia armor and tool materials.");
    }
}
