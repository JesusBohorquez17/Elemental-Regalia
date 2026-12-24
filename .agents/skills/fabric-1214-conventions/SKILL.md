---
name: fabric-1214-conventions
description: >-
  Strict engineering conventions for Fabric 1.21.4 with Mojang Official Mappings
  in Elemental Regalia: mandatory items/*.json descriptors, Item.Properties.setId,
  EquipmentAsset & ArmorMaterial, EntityRenderState extraction, Fabric AttachmentType,
  and CustomPacketPayload networking.
---

# Fabric 1.21.4 + Mojmaps Conventions (`elemental_regalia`)

Use this skill whenever writing or reviewing Java code, Mixins, or JSON assets for **Elemental Regalia** on **Minecraft 1.21.4 (Fabric)** with **Mojang Official Mappings** (`loom.officialMojangMappings()`).

## 1. Mandatory 1.21.4 Item Registration & Descriptors
- **Registry ID on Properties:** Every registered `Item` MUST pass its `ResourceKey<Item>` via `new Item.Properties().setId(key)` before constructing the `Item`. Omitting `.setId(key)` crashes at startup (`Item id not set`).
- **Use Mojang Mapping names:** Use `ResourceLocation` (not Yarn `Identifier`), `BuiltInRegistries`, `Registries`, `Item.Properties`, `ArmorItem`, `ArmorMaterial`, `ArmorType`, `EquipmentAsset`, `EquipmentAssets`.
- **Mandatory Item Descriptor JSON:** Every item registered in `ModItems.java` MUST have a corresponding descriptor file at:
  `src/main/resources/assets/elemental_regalia/items/<item_id>.json`
  pointing to its model, e.g.:
  ```json
  {
    "model": {
      "type": "minecraft:model",
      "model": "elemental_regalia:item/<item_id>"
    }
  }
  ```
- **Model & Translations:** Every item must also have `assets/elemental_regalia/models/item/<item_id>.json` and entries `"item.elemental_regalia.<item_id>"` in both `lang/es_es.json` and `lang/en_us.json`.
- Always run `python scripts/check_1214_items.py` after adding or renaming items.

## 2. Armor via `EquipmentAsset` & `ArmorMaterial`
- Minecraft 1.21.4 replaced `ArmorMaterial` texture layers with data-driven `EquipmentAsset` keys.
- Define a `ResourceKey<EquipmentAsset>` using `EquipmentAssets.ROOT_ID`:
  ```java
  public static final ResourceKey<EquipmentAsset> WIND_RONIN_ASSET =
      ResourceKey.create(EquipmentAssets.ROOT_ID, ResourceLocation.fromNamespaceAndPath(ElementalRegalia.MOD_ID, "wind_ronin"));
  ```
- Create the matching JSON asset at:
  `src/main/resources/assets/elemental_regalia/equipment/<asset_id>.json`
  declaring `"layers": { "humanoid": [...], "humanoid_leggings": [...] }`.
- Pass `ArmorMaterial` + `ArmorType` into `ArmorItem` (or custom subclasses) and attach custom attribute modifiers (e.g., `+5%` movement speed on leggings/boots) via `ItemAttributeModifiers` or `DataComponents.EQUIPPABLE`.

## 3. Rendering with `EntityRenderState`
- In 1.21.4, entity and player renderers MUST NOT read `Player` or `LivingEntity` state directly inside `render()`.
- All dynamic gameplay state needed for rendering (e.g., `gustCharges`, `comboIndex`, `isSheathed` for `katana_saya` visibility, `iaiStanceTicks`, `isDashing`, guard posture) MUST be extracted inside `extractRenderState(...)` into a custom `PlayerRenderState` extension (via Mixin duck interface) or GeckoLib `GeoRenderState` / `DataTicket`.
- Client-only code must stay strictly inside `com.elementalregalia.client` and be registered via `ClientModInitializer`.

## 4. Persistent / Synced Player State (`AttachmentType`)
- Store per-player combat and set state (such as `RoninPlayerData`) using Fabric API's `AttachmentRegistry` (`AttachmentType<T>`) with a `Codec` for persistence where appropriate and `copyOnDeath()` configured intentionally.
- Never store mutable player state in static maps keyed by `Player` instances (prevents memory leaks and dimension-change bugs).

## 5. Networking (`CustomPacketPayload`)
- All client-server packets must implement `CustomPacketPayload` with a static `CustomPacketPayload.Type<T>` and a `StreamCodec<RegistryFriendlyByteBuf, T>`.
- Register payload types once during common init via `PayloadTypeRegistry.playS2C().register(...)` and `PayloadTypeRegistry.playC2S().register(...)`.
- Register S2C receivers in `ClientModInitializer` (`ClientPlayNetworking.registerGlobalReceiver`) and C2S receivers in `ModInitializer` (`ServerPlayNetworking.registerGlobalReceiver`).
- Always validate C2S packets on the server (e.g., `AirJumpPayload` must verify full set equipped and `gustCharges >= 1` server-side).
