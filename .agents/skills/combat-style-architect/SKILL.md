---
name: combat-style-architect
description: >-
  Extensible architecture guide for Elemental Regalia sets and combat styles:
  implementing ElementalSet, SetTracker, CombatStyle, AttackStep, sheathing/stance
  cycles, directional hitboxes, and YACL configuration integration.
---

# Combat Style & Elemental Set Architect (`elemental_regalia`)

Use this skill when designing, implementing, or extending elemental armor sets (`ElementalSet`) and weapon combat styles (`CombatStyle`) in `com.elementalregalia`.

## 1. Two-Pillar Modular Architecture
Elemental Regalia separates **Set Synergies** from **Weapon Combat Mechanics**:
1. **`core/set/` (`ElementalSet`, `SetTracker`):**
   - Each elemental set implements `ElementalSet` with a unique `ResourceLocation` ID, references to its 4 armor items + signature weapon, full-set detection (`isFullSetEquipped(LivingEntity)`), passive tick hook (`tickFullSetPassive(Player)`), and active-ability eligibility check.
   - `SetTracker` maintains the registry of all `ElementalSet` instances and provides fast lookup (`getActiveSet(LivingEntity)`).
2. **`core/combat/` (`CombatStyle`, `AttackStep`, `CombatStyleRegistry`):**
   - Each weapon archetype implements `CombatStyle` (e.g., `IaijutsuCombatStyle`, future `VikingAxeCombatStyle`, `NaginataCombatStyle`, `ShinobiDaggerCombatStyle`).
   - A `CombatStyle` defines:
     - `id()`: Unique `ResourceLocation`.
     - `comboResetTicks()`: Combo window before resetting to step `0` (default `24` ticks / `1.2s`).
     - `steps()`: Ordered immutable list of `AttackStep`.
     - `supportsSheathing()` & `autoSheathDelayTicks()`: Optional sheathing cycle (e.g., `60` ticks / `3.0s` for Iaijutsu).
     - `twoHandedGuard()`: Whether the weapon uses a two-handed idle/guard pose while drawn.

## 2. `AttackStep` Specification
Each step in a `CombatStyle` combo chain is an immutable `AttackStep` record containing:
- `name`: Step identifier (e.g., `"nukitsuke"`, `"kesagiri"`, `"gyaku_kesagiri"`, `"kirioroshi"`).
- `hitShape`: `HitShape` enum (`HORIZONTAL_SWEEP`, `DIAGONAL_SLASH_DOWN`, `DIAGONAL_SLASH_UP`, `OVERHEAD_CLEAVE`, `THRUST`).
- `sweepAngleDegrees`: Arc width for sweep/diagonal shapes (e.g., `135f`, `120f`) or cone angle for cleave/thrust.
- `bonusReach`: Extra reach in blocks added to the player's entity interaction range (e.g., `+0.5f` for *Kirioroshi* or *Battō*).
- `damageMultiplier`: Multiplier applied to weapon attack damage (`1.0f`, `1.05f`, `1.10f`, `1.35f`).
- `knockbackMultiplier`: Horizontal knockback scale.
- `verticalLaunch`: Upward velocity (`vy`) applied on hit (e.g., `0.35f` on *Kirioroshi* to set up *Aerial Execution*).
- `vfxRollDegrees`: Visual tilt angle of the `wind_slash_arc` entity (`0f`, `-45f`, `+45f`, `90f`).

## 3. Reference Implementation: `IaijutsuCombatStyle` (Single Katana)
- **Sheathing Cycle (*Nōtō* / *Battō*):**
  - After `60 ticks` (`3.0s`) without attacking, the player performs *Chiburi* and sheathes the katana into `katana_saya` (`isSheathed = true`).
  - First attack from `isSheathed == true` triggers **Battō (Lightning Draw)**: `+20%` damage multiplier, `+0.5` bonus reach, and `+1` extra Gust Charge on hit.
- **4-Step Combo (window `24 ticks`):**
  1. `nukitsuke` — `HORIZONTAL_SWEEP`, `135°`, `1.0x` (`1.2x` on *Battō*), `vfxRoll = 0°`
  2. `kesagiri` — `DIAGONAL_SLASH_DOWN`, `120°`, `1.05x`, `vfxRoll = -45°`
  3. `gyaku_kesagiri` — `DIAGONAL_SLASH_UP`, `120°`, `1.10x`, `vfxRoll = 45°`
  4. `kirioroshi` — `OVERHEAD_CLEAVE`, `60°`, `+0.5` reach, `1.35x`, `vy = 0.35`, `vfxRoll = 90°`

## 4. YACL Configuration Rules
- Every balance-sensitive constant (combo window, auto-sheath delay, Battō bonus, cyclone cooldown, gust charge bonuses, evasion cap, VFX particle density) MUST be exposed in `ModConfig` (backed by YACL `ConfigClassHandler` JSON) rather than hardcoded.
- Always provide sensible defaults matching `SPEC.md` so the mod works out of the box even before opening Mod Menu.

## 5. Checklist for Adding a New Elemental Set
1. Register `EquipmentAsset`, `ArmorMaterial`, 4 armor items, signature weapon, and core material in `registry/`.
2. Implement `CombatStyle` in `set/<element>/` and register it in `CombatStyleRegistry`.
3. Implement `ElementalSet` in `set/<element>/` and register it in `SetTracker`.
4. Add 1.21.4 item descriptors (`assets/elemental_regalia/items/*.json`), models, equipment JSON, and `es_es`/`en_us` translations.
5. Add configurable balance parameters to `ModConfig` + YACL screen builder.
6. Run `python scripts/check_1214_items.py` and `./gradlew build`.
