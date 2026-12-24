---
name: geckolib-blockbench-pipeline
description: >-
  3D modeling, animation, and texture workflow for Elemental Regalia using Blockbench MCP,
  GeckoLib 4 (Fabric 1.21.4), biped* armor pivots, dynamic katana_saya visibility based on
  isSheathed, and Python/Pillow base + _glowmask.png emissive texture generation.
---

# GeckoLib 4 & Blockbench MCP Pipeline (`elemental_regalia`)

Use this skill when creating, editing, or validating 3D models (`.geo.json`), animations (`.animation.json`), and textures (`.png` + `_glowmask.png`) for armor, weapons, and VFX entities.

## 1. Reference Art & Visual Direction
Always inspect `docs/references/` before modeling or texturing:
- **Wind Ronin Armor (`wind_ronin_armor.geo.json`):**
  - `armorHead`: Woven straw conical *kasa* hat (`wind_ronin_helmet`) with two fluttering turquoise/cyan ribbons (`ribbon_left`, `ribbon_right`).
  - `armorBody`: Deep indigo kimono with white inner collar, gold clasp, turquoise wind-swirl obi sash, and **`katana_saya`** scabbard at the left waist.
  - `armorLeftArm` / `armorRightArm`: Kimono sleeves, forearm wraps with gold trim, and asymmetric dark-slate lamellar shoulder pauldron **`sode_pauldron`** on the left arm.
  - `armorLeftLeg` / `armorRightLeg`: Wide charcoal/indigo *hakama* trousers with white wind-cloud motifs and waist tassets (`kusazuri`).
  - `armorLeftBoot` / `armorRightBoot`: White *tabi* socks with cyan ankle wraps and straw *waraji* sandals.
- **Typhoon Whisper Katana (`typhoon_whisper.geo.json`):**
  - Total length `26px`: wrapped navy *tsuka* handle (`6px`) with gold pommel, circular golden *tsuba* guard (`3x3px`), slightly curved steel blade (`19px`) with glowing cyan wind runes/edge.
- **VFX Entities (`GeoEntity`, no collision):**
  - `cyclone_tornado.geo.json`: Multi-ring spiraling wind vortex.
  - `wind_slash_arc.geo.json`: Crescent slash arc orientable by `AttackStep` (horizontal, diagonal right, diagonal left, vertical).

## 2. Strict GeckoLib 4 `biped*` Armor Bone Hierarchy
For `GeoArmorRenderer` to track vanilla player limbs cleanly, armor models MUST use standard GeckoLib bone names and exact vanilla pivots (in Blockbench pixel units):
- `bipedHead` — pivot `[0, 24, 0]` (contains `armorHead`, `ribbon_left`, `ribbon_right`)
- `bipedBody` — pivot `[0, 24, 0]` (contains `armorBody`, `katana_saya`, `katana_saya_hilt`)
- `bipedRightArm` — pivot `[-5, 22, 0]` (contains `armorRightArm`)
- `bipedLeftArm` — pivot `[5, 22, 0]` (contains `armorLeftArm`, `sode_pauldron`)
- `bipedRightLeg` — pivot `[-2, 12, 0]` (contains `armorRightLeg`, `armorRightBoot`)
- `bipedLeftLeg` — pivot `[2, 12, 0]` (contains `armorLeftLeg`, `armorLeftBoot`)

## 3. Dynamic `katana_saya` Visibility Rule (`isSheathed`)
The scabbard at the waist is split into two logical parts:
- `katana_saya`: The scabbard body itself (always visible when chestplate is equipped).
- `katana_saya_hilt`: The katana handle + golden *tsuba* protruding from the scabbard mouth.
- **Visibility Rule:**
  - Show `katana_saya_hilt` (`setHidden(false)`) when `isSheathed == true` OR when the player is NOT holding `typhoon_whisper` in the main hand.
  - Hide `katana_saya_hilt` (`setHidden(true)`) when the player IS holding `typhoon_whisper` and `isSheathed == false` (blade drawn in combat).
- Read `isSheathed` strictly from the extracted render state (never call live `Player` attachment lookups mid-render).

## 4. Textures & Emissive `_glowmask.png` (Python + Pillow)
- Base textures live under:
  - `assets/elemental_regalia/textures/armor/`
  - `assets/elemental_regalia/textures/item/`
  - `assets/elemental_regalia/textures/entity/`
- For GeckoLib's `AutoGlowingGeoLayer`, every emissive texture MUST have a sibling file with the exact suffix `_glowmask.png` and identical dimensions (e.g., `typhoon_whisper.png` + `typhoon_whisper_glowmask.png`).
- Pixels that should NOT glow must be fully transparent (`RGBA(0, 0, 0, 0)`). Glowing cyan wind runes/edges use bright cyan (`#5CEBFF` / `#9EFAFF`).
- Use Python (`Pillow`) scripts to generate/adjust pixel-art textures and glowmasks reproducibly.

## 5. Mandatory AAA Workflow Rules (Non-Negotiable)
Every new model, animation, or visual polish MUST strictly follow these three rules:

### Rule A — Blueprint de Cotas (Dimension & Proportion Blueprint)
Before creating or editing any geometry via Blockbench MCP, inspect `docs/references/` and draft a concise **Blueprint de Cotas** table specifying:
- Exact widths, heights, thicknesses, and segment lengths (in Blockbench pixels).
- Tilt / flare angles (e.g., katana curvature, kasa slope, sode lamellar flare, saya angle).
- Exact bone and cube pivot coordinates (`[x, y, z]`) matching vanilla `biped*` anchors or weapon grip alignment.

### Rule B — Auto-crítica Visual Obligatoria (Mandatory Visual Self-Critique)
After exporting `.geo.json` and `.png` (plus `_glowmask.png` if emissive):
1. Run `python scripts/validate_geckolib_assets.py` to verify JSON syntax, `biped*` bones, and `_glowmask.png` pairs.
2. Run `python scripts/preview_geo.py <model.geo.json> <texture.png> [glowmask.png]` to generate `docs/previews/<name>_4views.png` (Frontal, Lateral, Trasera, Perspectiva 3/4 + Glowmask Check inset).
3. **Open and visually inspect** `docs/previews/<name>_4views.png` side-by-side against `docs/references/`.
4. Check explicitly for:
   - Stair-stepping / harsh silhouette breaks
   - Z-fighting or coplanar overlapping faces
   - Floating or detached pieces
   - Incorrect proportions, misaligned UVs, or unintended pixels glowing in the Glowmask Check inset
5. If ANY defect is found, fix the model/texture and regenerate `*_4views.png` until clean. **Never report a modeling task as done without passing this visual inspection.**

### Rule C — Animaciones Suaves (Smooth Keyframe Interpolation)
Purely linear keyframes are **forbidden** in GeckoLib `.animation.json` files:
- Use `"lerp_mode": "catmullrom"` or easing curves (`"easeInOutSine"`, `"easeOutCubic"`, etc.) for cloth, ribbons (`ribbon_left`, `ribbon_right`), breathing idles, sheathing/drawing arcs, and VFX entities (`cyclone_tornado`, `wind_slash_arc`).
- Verify smooth loop continuity (start and end poses match cleanly with non-linear tangents) so no robotic snapping occurs in-game.
