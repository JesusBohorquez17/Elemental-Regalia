#!/usr/bin/env python3
"""
Generates AAA pixel-art textures for Wind Ronin Armor (128x128) + 2D item icons (16x16):
  1. assets/elemental_regalia/textures/armor/wind_ronin_armor.png (128x128)
  2. assets/elemental_regalia/textures/armor/wind_ronin_armor_glowmask.png (128x128)
  3. Six 16x16 2D pixel-art item icons in assets/elemental_regalia/textures/item/

AAA Visual Polish Rules:
  - Softened woven cloth micro-texture on indigo kimono & white forearm bandages
    (zero harsh diagonal pinstripes).
  - Painted Ambient Occlusion (AO) hue-shifted toward deep twilight indigo-navy
    (under kasa brim, under obi, in hakama pleats, and between sode_pauldron plates;
    ZERO flat gray or pure black).
  - Crisp woven bamboo kasa rings & crisp white wind-cloud swirls along hakama hems.
  - Selective _glowmask.png illuminating EXCLUSIVELY:
      1) Rear cyan ribbons,
      2) Obi wind-energy swirls,
      3) Frontal amulet jewel core,
      4) Cyan ankle talismans (ofuda),
    with ZERO leaks onto cloth, cheek straps, bandages, scabbard, or bamboo.
"""

from __future__ import annotations

import math
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "elemental_regalia"
ARMOR_TEX_DIR = ASSETS / "textures" / "armor"
ITEM_TEX_DIR = ASSETS / "textures" / "item"


def clamp_u8(v: float) -> int:
    return max(0, min(255, int(round(v))))


def lerp_rgba(
    c0: tuple[int, int, int, int],
    c1: tuple[int, int, int, int],
    t: float,
) -> tuple[int, int, int, int]:
    t = max(0.0, min(1.0, t))
    return (
        clamp_u8(c0[0] + (c1[0] - c0[0]) * t),
        clamp_u8(c0[1] + (c1[1] - c0[1]) * t),
        clamp_u8(c0[2] + (c1[2] - c0[2]) * t),
        clamp_u8(c0[3] + (c1[3] - c0[3]) * t),
    )


def weave_noise(x: int, y: int) -> float:
    """Organic non-diagonal linen micro-weave in [-1.0, +1.0]."""
    h = ((x * 73856093) ^ (y * 19349663)) & 0xFFFF
    n1 = (h / 65535.0) * 2.0 - 1.0
    cross = 0.35 if ((x % 2) ^ (y % 2)) else -0.35
    return 0.55 * n1 + 0.45 * cross


def fill_rect(px, x0: int, y0: int, w: int, h: int, color: tuple[int, int, int, int]) -> None:
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            px[x, y] = color


def generate_armor_textures() -> None:
    ARMOR_TEX_DIR.mkdir(parents=True, exist_ok=True)
    base = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    glow = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    bp = base.load()
    gp = glow.load()

    # -------------------------------------------------------------------------
    # Hue-Shifted AAA Palette (ZERO pure black, ZERO flat neutral gray)
    # -------------------------------------------------------------------------
    # Bamboo / Straw (warm sunlit gold -> ochre -> deep indigo-infused umber AO)
    STRAW_SPEC = (244, 218, 160, 255)
    STRAW_LIGHT = (224, 191, 128, 255)
    STRAW_MID = (194, 158, 98, 255)
    STRAW_DARK = (156, 122, 74, 255)
    STRAW_RIM = (122, 92, 56, 255)
    STRAW_UNDER_MID = (92, 68, 48, 255)
    STRAW_UNDER_AO = (56, 44, 46, 255)
    KASA_RING_AO = (28, 30, 52, 255)      # Deep indigo-shifted inner bamboo ring AO

    # Indigo Kimono (twilight indigo AO -> rich royal-navy -> slate-indigo highlight)
    INDIGO_AO = (18, 24, 48, 255)
    INDIGO_DEEP = (25, 34, 64, 255)
    INDIGO_DARK = (36, 48, 84, 255)
    INDIGO_MID = (48, 63, 104, 255)
    INDIGO_HIGHLIGHT = (68, 86, 134, 255)

    # White Collar / Tabi / Forearm Bandages (warm ivory-white -> cool periwinkle-indigo AO)
    CLOTH_WHITE = (238, 243, 250, 255)
    CLOTH_SOFT = (214, 224, 238, 255)
    CLOTH_SHADE = (178, 193, 216, 255)
    CLOTH_AO = (132, 150, 182, 255)

    # Turquoise / Cyan Wind Silk & Selective Bioluminescence
    TURQ_AO = (18, 64, 86, 255)
    TURQ_DARK = (26, 98, 118, 255)
    TURQ_MID = (44, 148, 166, 255)
    TURQ_BRIGHT = (74, 198, 214, 255)
    CYAN_GLOW = (96, 238, 255, 255)
    CYAN_CORE = (194, 253, 255, 255)

    # Black-Lacquered Armor & Scabbard (midnight indigo-slate -> cool specular blue-slate)
    LACQUER_AO = (17, 22, 40, 255)
    LACQUER_DEEP = (24, 31, 52, 255)
    LACQUER_MID = (36, 46, 72, 255)
    LACQUER_SHEEN = (56, 70, 102, 255)
    LACQUER_SPEC = (82, 100, 136, 255)

    # Burnished Gold Fittings (matched to typhoon_whisper)
    GOLD_UMBRA = (92, 58, 18, 255)
    GOLD_SHADOW = (134, 90, 24, 255)
    GOLD_DARK = (174, 124, 34, 255)
    GOLD_MID = (216, 164, 52, 255)
    GOLD_BRIGHT = (244, 204, 88, 255)
    GOLD_SPEC = (255, 238, 164, 255)

    # Charcoal-Indigo Flared Hakama (indigo-shifted pleats + crisp white clouds)
    HAKAMA_AO = (17, 22, 40, 255)
    HAKAMA_VALLEY = (24, 31, 54, 255)
    HAKAMA_MID = (37, 46, 73, 255)
    HAKAMA_RIDGE = (52, 64, 96, 255)
    CLOUD_CORE = (234, 243, 252, 255)
    CLOUD_MID = (168, 188, 214, 255)
    CLOUD_SOFT = (98, 118, 152, 255)

    # Tsuka handle wrap (matched 1:1 to typhoon_whisper)
    SAME_NAVY = (18, 28, 48, 255)
    ITO_SHADOW = (30, 88, 132, 255)
    ITO_MID = (52, 138, 188, 255)
    ITO_SKY = (92, 190, 232, 255)
    ITO_SPEC = (154, 230, 255, 255)

    # =========================================================================
    # 1A. KASA TOP WOVEN BAMBOO CONE [u=0..32, v=0..32] (ZERO GLOW)
    #     Radial slant s maps to v=16..32 across all 12 conical sectors so
    #     concentric bamboo rings wrap 360 deg seamlessly with zero seam ticks!
    # =========================================================================
    for y in range(0, 32):
        for x in range(0, 32):
            r = abs(y - 15.5) if y >= 15 else math.hypot(x - 15.5, y - 15.5)
            t_rad = min(1.0, r / 16.0)
            # Crisp concentric bamboo binding rings + woven basketry strips
            ring = (int(round(r)) % 4 == 3) and r >= 2.5
            basket = ((x // 2) + (y // 2)) % 2 == 0
            fine_rib = (x % 2 == 0)

            base_col = lerp_rgba(STRAW_SPEC, STRAW_DARK, t_rad ** 0.95)
            if ring:
                col = lerp_rgba(base_col, STRAW_RIM, 0.34)
            elif basket:
                col = lerp_rgba(base_col, STRAW_LIGHT if fine_rib else STRAW_MID, 0.26)
            else:
                col = lerp_rgba(base_col, STRAW_DARK, 0.20)

            if y >= 31:
                col = lerp_rgba(col, STRAW_RIM, 0.48)
            bp[x, y] = col

    # =========================================================================
    # 1B. KASA UNDERSIDE & DARK INNER HEAD-RING AO [u=0..32, v=96..128] (ZERO GLOW)
    # =========================================================================
    for dy in range(0, 32):
        for x in range(0, 32):
            y = 96 + dy
            r = abs(dy - 15.5) if dy >= 15 else math.hypot(x - 15.5, dy - 15.5)
            t_rad = min(1.0, r / 16.0)
            basket = ((x // 2) + (dy // 2)) % 2 == 0
            if t_rad < 0.44:
                # Deep indigo-shifted crown & head-ring AO
                col = lerp_rgba(KASA_RING_AO, STRAW_UNDER_AO, t_rad / 0.44)
            else:
                # Shaded underside bamboo with strong inner-brim AO gradient
                u_t = (t_rad - 0.44) / 0.56
                col = lerp_rgba(STRAW_UNDER_AO, STRAW_UNDER_MID, u_t)
                if basket:
                    col = lerp_rgba(col, STRAW_RIM, 0.22 * u_t)
            bp[x, y] = col

    # =========================================================================
    # 1C. FRONTAL AMULET: Gold Bezel [32..42, 0..10] (NO GLOW) + Cyan Jewel [44..48, 2..6] (GLOW!)
    # =========================================================================
    for y in range(0, 10):
        for x in range(32, 42):
            edge = x in (32, 41) or y in (0, 9)
            inner = 34 <= x <= 39 and 2 <= y <= 7
            if edge:
                bp[x, y] = GOLD_UMBRA if y >= 7 else GOLD_SHADOW
            elif inner:
                bp[x, y] = GOLD_SPEC if (x + y <= 39) else GOLD_MID
            else:
                bp[x, y] = GOLD_BRIGHT if y <= 3 else GOLD_DARK

    # Isolated Frontal Amulet Cyan Core [44..48, 2..6] -> SELECTIVE GLOW #1
    for y in range(2, 6):
        for x in range(44, 48):
            is_center = x in (45, 46) and y in (3, 4)
            bp[x, y] = CYAN_CORE if is_center else CYAN_GLOW
            gp[x, y] = (204, 254, 255, 250) if is_center else (92, 235, 255, 215)

    # =========================================================================
    # 1D. CASCADING REAR CYAN RIBBONS [34..54, 16..24] -> SELECTIVE GLOW #2
    #     & DIAGONAL CHEEK CHIN-STRAPS [56..63, 16..30] -> STRICTLY NON-GLOWING!
    # =========================================================================
    for y in range(16, 24):
        for x in range(34, 54):
            # t_len = 0 under kasa brim (AO), t_len = 1 at swallowtail tip
            t_len = (x - 34) / 19.0
            border = y in (16, 23)
            sheen_wave = math.sin((x - 34) * 0.55 + (y - 16) * 0.45) > 0.35
            if t_len < 0.18:
                # Subtle AO where ribbon emerges from under the kasa brim
                col = lerp_rgba(TURQ_AO, TURQ_MID, t_len / 0.18)
                g_alpha = int(85 + 75 * (t_len / 0.18))
            else:
                col = lerp_rgba(TURQ_MID, CYAN_GLOW, (t_len - 0.18) / 0.82)
                if sheen_wave and not border:
                    col = lerp_rgba(col, CYAN_CORE, 0.45)
                g_alpha = int(165 + 65 * ((t_len - 0.18) / 0.82))
            if border:
                col = lerp_rgba(col, TURQ_DARK, 0.45)
                g_alpha = int(g_alpha * 0.65)
            bp[x, y] = col
            gp[x, y] = (col[0], min(255, col[1] + 12), 255, g_alpha)

    # Non-glowing diagonal cheek chin-strap [56..63, 16..30]
    for y in range(16, 30):
        t_v = (y - 16) / 13.0
        for x in range(56, 63):
            # Darker AO at top under kasa brim & bottom under chin
            ao = 0.55 if t_v < 0.18 else (0.35 if t_v > 0.82 else 0.0)
            col = TURQ_MID if (x in (58, 59, 60)) else TURQ_DARK
            bp[x, y] = lerp_rgba(col, TURQ_AO, ao)

    # =========================================================================
    # 2. KIMONO TORSO [0..48, 32..56] + 3D V-LAPELS/CUFFS [96..120, 36..62] (ZERO GLOW)
    # =========================================================================
    for y in range(32, 56):
        v_t = (y - 32) / 23.0
        for x in range(0, 48):
            w = weave_noise(x, y)
            # Smooth vertical shading + deep painted AO above obi (y=50..55)
            base_indigo = lerp_rgba(INDIGO_MID, INDIGO_DARK, v_t * 0.65)
            if w > 0.25:
                base_indigo = lerp_rgba(base_indigo, INDIGO_HIGHLIGHT, 0.16 * w)
            elif w < -0.25:
                base_indigo = lerp_rgba(base_indigo, INDIGO_DEEP, 0.20 * (-w))

            # Under-obi & waist crease AO (y = 49..55)
            if y >= 49:
                obi_ao = (y - 48) / 7.0
                base_indigo = lerp_rgba(base_indigo, INDIGO_AO, 0.78 * obi_ao)

            # Left torso side [40..48] gets painted AO from sode_pauldron & katana_saya
            if x >= 40:
                base_indigo = lerp_rgba(base_indigo, INDIGO_AO, 0.42)
            # Subtle V-neck chest recess AO on front torso [4..12, 32..43]
            if 4 <= x <= 11 and 32 <= y <= 43:
                cx_dist = abs(x - 7.5)
                if cx_dist <= max(0.8, 4.2 - (y - 32) * 0.35):
                    base_indigo = lerp_rgba(base_indigo, INDIGO_AO, 0.62)

            bp[x, y] = base_indigo

    # 3D Inner White Juban Collar [96..104, 36..52] (cool periwinkle-indigo AO shading)
    for y in range(36, 52):
        t_y = (y - 36) / 15.0
        for x in range(96, 104):
            col = lerp_rgba(CLOTH_WHITE, CLOTH_SHADE, t_y * 0.75)
            if x in (96, 103):
                col = lerp_rgba(col, CLOTH_AO, 0.55)
            bp[x, y] = col

    # 3D Outer Indigo Kimono Lapels [104..114, 36..56] (crisp white/ice inner fold + indigo drop-shadow)
    for y in range(36, 56):
        t_y = (y - 36) / 19.0
        for x in range(104, 114):
            dx = x - 104
            if dx == 0:
                col = lerp_rgba(CLOTH_WHITE, CLOTH_SHADE, t_y * 0.5)
            elif dx == 1:
                col = INDIGO_HIGHLIGHT
            elif dx >= 8:
                col = INDIGO_AO
            else:
                col = lerp_rgba(INDIGO_MID, INDIGO_DEEP, t_y * 0.65)
            bp[x, y] = col

    # Golden Chest Clasp [114..120, 36..42] (NO GLOW)
    for y in range(36, 42):
        for x in range(114, 120):
            if y == 36 or x == 114:
                bp[x, y] = GOLD_SPEC
            elif y == 41 or x == 119:
                bp[x, y] = GOLD_SHADOW
            else:
                bp[x, y] = GOLD_BRIGHT if (y <= 38) else GOLD_MID

    # +0.40px 3D Raised Kimono Sleeve Cuff [96..116, 56..62] (indigo cuff + crisp white lower trim + underside AO)
    for y in range(56, 62):
        for x in range(96, 116):
            if y == 56:
                bp[x, y] = INDIGO_AO
            elif y in (57, 58):
                bp[x, y] = INDIGO_MID if (weave_noise(x, y) > 0) else INDIGO_DARK
            elif y == 59:
                bp[x, y] = CLOTH_WHITE
            elif y == 60:
                bp[x, y] = CLOTH_SHADE
            else:
                bp[x, y] = INDIGO_AO

    # =========================================================================
    # 3. OBI SASH [48..88, 32..40], 3D KNOT [48..60, 42..50], TAILS [88..96, 32..46]
    #    SELECTIVE GLOW #3: Only the crisp luminous wind-swirl energy lines!
    # =========================================================================
    for y in range(32, 40):
        for x in range(48, 88):
            if y == 32:
                bp[x, y] = TURQ_AO
            elif y == 39:
                bp[x, y] = TURQ_AO
            elif y in (33, 38):
                bp[x, y] = TURQ_DARK
            else:
                w = weave_noise(x, y)
                bp[x, y] = lerp_rgba(TURQ_MID, TURQ_BRIGHT, 0.35 + 0.25 * max(0.0, w))

    # Crisp wind-swirl energy pattern on Obi front & back (SELECTIVE GLOW #3A)
    obi_energy_pixels = [
        (51, 35), (52, 34), (53, 34), (54, 35), (54, 36), (53, 37), (52, 36),
        (57, 36), (58, 35), (59, 35), (60, 36), (61, 37), (62, 36),
        (71, 35), (72, 34), (73, 35), (73, 36), (72, 37), (71, 36),
        (76, 36), (77, 35), (78, 35), (79, 36),
    ]
    for sx, sy in obi_energy_pixels:
        bp[sx, sy] = CYAN_CORE
        gp[sx, sy] = (156, 250, 255, 230)

    # 3D Front Obi Knot [48..60, 42..50] with diagonal silk fold AO + glowing wind crest
    for y in range(42, 50):
        for x in range(48, 60):
            edge = x in (48, 59) or y in (42, 49)
            fold_crease = abs((x - 48) - (y - 42) * 1.4) < 1.1
            if edge:
                bp[x, y] = TURQ_AO
            elif fold_crease:
                bp[x, y] = TURQ_DARK
            else:
                bp[x, y] = TURQ_BRIGHT if (y <= 45) else TURQ_MID

    for sx, sy in [(53, 45), (54, 45), (55, 46), (54, 47), (53, 46)]:
        bp[sx, sy] = CYAN_CORE
        gp[sx, sy] = (168, 252, 255, 235)

    # Obi Hanging Tails [88..96, 32..46] (deep AO under knot at top y=32..34)
    for y in range(32, 46):
        t_y = (y - 32) / 13.0
        for x in range(88, 96):
            if y <= 33:
                bp[x, y] = TURQ_AO
            elif x in (88, 95) or y == 45:
                bp[x, y] = TURQ_DARK
            else:
                bp[x, y] = lerp_rgba(TURQ_MID, TURQ_BRIGHT, t_y * 0.6)

    for sx, sy in [(91, 38), (92, 37), (93, 38), (93, 39), (92, 40), (91, 39), (92, 42), (92, 43)]:
        bp[sx, sy] = CYAN_CORE
        gp[sx, sy] = (160, 250, 255, 230)

    # =========================================================================
    # 4. SODE PAULDRON & KUSAZURI [64..96, 0..16] (Curved Black Lacquer + Plate AO)
    #    & SLEEVES + SOFTENED WHITE FOREARM BANDAGES [64..96, 16..32] (ZERO GLOW!)
    # =========================================================================
    def paint_lacquer_plate(u0: int, v0: int, w: int, h: int, has_top_overlap_ao: bool) -> None:
        for dy in range(h):
            for dx in range(w):
                x, y = u0 + dx, v0 + dy
                if has_top_overlap_ao and dy in (0, 1):
                    # Deep indigo-lacquer AO under overlapping upper plate!
                    col = LACQUER_AO if dy == 0 else LACQUER_DEEP
                elif dy == h - 1:
                    col = LACQUER_AO
                elif dy == h - 2:
                    # Crisp specular lacquer rim along lower plate edge
                    col = LACQUER_SPEC if (1 < dx < w - 2) else LACQUER_SHEEN
                elif dx in (0, w - 1):
                    col = LACQUER_AO
                elif dy == (2 if has_top_overlap_ao else 1):
                    col = LACQUER_SHEEN
                else:
                    col = LACQUER_MID if (dy % 2 == 0) else LACQUER_DEEP
                bp[x, y] = col

        # Subtle antique-gold silk odoshi lacing pairs (replaces noisy yellow polka-dots!)
        for lx in (u0 + 3, u0 + w - 4):
            if v0 + 3 < v0 + h - 1:
                bp[lx, v0 + 2] = GOLD_MID
                bp[lx, v0 + 3] = GOLD_SHADOW

    paint_lacquer_plate(64, 0, 16, 8, has_top_overlap_ao=False)  # Sode Plate 1 (top)
    paint_lacquer_plate(80, 0, 16, 8, has_top_overlap_ao=True)   # Sode Plate 2 (mid, deep AO)
    paint_lacquer_plate(64, 8, 16, 8, has_top_overlap_ao=True)   # Sode Plate 3 (low, deep AO)
    paint_lacquer_plate(80, 8, 16, 8, has_top_overlap_ao=True)   # Kusazuri thigh plates

    # Wide Kimono Sleeves [64..80, 16..32] (soft woven indigo + shoulder/cuff AO)
    for y in range(16, 32):
        t_y = (y - 16) / 15.0
        for x in range(64, 80):
            w = weave_noise(x, y)
            col = lerp_rgba(INDIGO_MID, INDIGO_DARK, t_y * 0.55)
            if w > 0.2:
                col = lerp_rgba(col, INDIGO_HIGHLIGHT, 0.16 * w)
            elif w < -0.2:
                col = lerp_rgba(col, INDIGO_DEEP, 0.20 * (-w))
            if y >= 28:
                col = lerp_rgba(col, INDIGO_AO, 0.50)
            bp[x, y] = col

    # Softened White Forearm Bandages [80..96, 16..32] (layered horizontal cloth wraps, ZERO harsh diagonals, ZERO GLOW!)
    for y in range(16, 32):
        for x in range(80, 96):
            if y == 16:
                # Deep AO tucked directly under the +0.4px wide kimono sleeve cuff!
                bp[x, y] = CLOTH_AO
            elif y >= 28:
                # Non-glowing wrist bracer trim (lacquer + antique gold + shaded teal)
                if y == 28:
                    bp[x, y] = GOLD_MID if (x % 2 == 0) else GOLD_DARK
                elif y in (29, 30):
                    bp[x, y] = TURQ_MID if y == 29 else TURQ_DARK
                else:
                    bp[x, y] = LACQUER_DEEP
            else:
                # Soft overlapping cloth bandage folds (3px wrap period + gentle wave, hue-shifted cool AO)
                band_pos = (y - 17 + (1 if (x - 80) >= 8 else 0)) % 3
                w = weave_noise(x, y) * 0.15
                if band_pos == 0:
                    col = lerp_rgba(CLOTH_WHITE, CLOTH_SOFT, 0.25 + max(0.0, w))
                elif band_pos == 1:
                    col = lerp_rgba(CLOTH_SOFT, CLOTH_SHADE, 0.35 + max(0.0, -w))
                else:
                    col = lerp_rgba(CLOTH_SHADE, CLOTH_AO, 0.45)
                bp[x, y] = col

    # =========================================================================
    # 5. FLARED HAKAMA [0..48, 64..96] (Under-Obi AO + Indigo Pleats + Crisp Clouds)
    # =========================================================================
    for y in range(64, 96):
        for x in range(0, 48):
            # Smooth cylindrical vertical pleats (period 4px) hue-shifted to deep indigo
            phase = x % 4
            if phase == 0:
                col = HAKAMA_VALLEY
            elif phase == 2:
                col = HAKAMA_RIDGE
            else:
                col = HAKAMA_MID

            # Slight cloth weave
            w = weave_noise(x, y)
            if w > 0.3:
                col = lerp_rgba(col, HAKAMA_RIDGE, 0.14)

            # Strong painted under-obi AO at top of hakama (y = 64..69)
            if y <= 69:
                ao_t = 1.0 - (y - 64) / 6.0
                col = lerp_rgba(col, HAKAMA_AO, 0.85 * ao_t)
            # Clean dark bottom hem border (y = 94..95)
            elif y >= 94:
                col = HAKAMA_AO if y == 95 else HAKAMA_VALLEY

            bp[x, y] = col

    # Crisp White Japanese Wind-Cloud Swirls (kumogata) near lower hem (y = 81..92)
    cloud_motif = [
        "....sCCCCs....",
        "..sCCmmmmCCs..",
        ".sCm......mCs.",
        ".Cm..sCCs..mC.",
        ".Cm.CCmmCs.mC.",
        "..sCmmCCs.sCs.",
        "....ss..sCCm..",
        ".sCCs..sCm....",
        "sCmmCCCCms....",
        ".sCCCCCCs.....",
    ]
    for panel_u in (1, 17, 33):
        for dy, row in enumerate(cloud_motif):
            for dx, ch in enumerate(row):
                tx, ty = panel_u + dx, 82 + dy
                if tx < 48 and ty < 94:
                    if ch == "C":
                        bp[tx, ty] = CLOUD_CORE
                    elif ch == "m":
                        bp[tx, ty] = CLOUD_MID
                    elif ch == "s":
                        bp[tx, ty] = lerp_rgba(bp[tx, ty], CLOUD_SOFT, 0.75)

    # =========================================================================
    # 6. TABI SOCKS [48..64, 64..80], NON-GLOWING ANKLE WRAP [64..78, 64..74],
    #    SELECTIVE GLOW #4 OFUDA TALISMANS [82..90, 66..78], WARAJI [48..80, 80..96]
    # =========================================================================
    # White Tabi Sock
    for y in range(64, 80):
        t_y = (y - 64) / 15.0
        for x in range(48, 64):
            edge = x in (48, 63) or y in (64, 79)
            col = lerp_rgba(CLOTH_WHITE, CLOTH_SOFT, t_y * 0.5)
            if edge:
                col = lerp_rgba(col, CLOTH_SHADE, 0.65)
            bp[x, y] = col

    # Non-Glowing Shaded Turquoise Ankle Cloth Wrap [64..78, 64..74] (ZERO GLOW!)
    for y in range(64, 74):
        for x in range(64, 78):
            if y in (64, 73):
                bp[x, y] = TURQ_AO
            elif y in (65, 72):
                bp[x, y] = TURQ_DARK
            else:
                bp[x, y] = TURQ_MID if ((x + y) % 2 == 0) else TURQ_BRIGHT

    # Glowing Celeste Ofuda Ankle Talismans [82..90, 66..78] -> SELECTIVE GLOW #4
    for y in range(66, 78):
        for x in range(82, 90):
            border = x in (82, 89) or y in (66, 77)
            # Vertical glowing wind-rune calligraphy down center of ofuda paper
            rune = (x in (85, 86) and y in (68, 69, 71, 72, 74, 75)) or (
                x in (84, 87) and y in (69, 72, 74)
            )
            if border:
                bp[x, y] = TURQ_MID
                gp[x, y] = (72, 218, 242, 135)
            elif rune:
                bp[x, y] = CYAN_CORE
                gp[x, y] = (204, 254, 255, 250)
            else:
                bp[x, y] = CYAN_GLOW
                gp[x, y] = (104, 240, 255, 205)

    # Woven Straw Waraji Sandal Soles & Straps [48..80, 80..96] (ZERO GLOW)
    for y in range(80, 96):
        for x in range(48, 80):
            border = x in (48, 61, 62, 79) or y in (80, 95)
            weave = ((x // 2) + y) % 2 == 0
            if x >= 62:
                # Underside of sole (darker umber ground AO)
                bp[x, y] = STRAW_UNDER_AO if border else (STRAW_RIM if weave else STRAW_UNDER_MID)
            else:
                bp[x, y] = STRAW_RIM if border else (STRAW_LIGHT if weave else STRAW_MID)

    # =========================================================================
    # 7. KATANA SAYA & HILT-IN-SAYA [96..128, 0..32] (Clean Horizontal UVs, ZERO GLOW!)
    # =========================================================================
    # Horizontal Lacquered Scabbard Body [96..126, 2..8] (30x6 horizontal layout!)
    for y in range(2, 8):
        for x in range(96, 126):
            # Subtle painted turquoise lacquer ring bands (non-glowing, matches ref 2)
            is_ring = x in (106, 107, 117, 118)
            if is_ring:
                if y in (2, 7):
                    bp[x, y] = TURQ_AO
                elif y == 3:
                    bp[x, y] = TURQ_BRIGHT
                else:
                    bp[x, y] = TURQ_MID
            else:
                if y in (2, 7):
                    bp[x, y] = LACQUER_AO
                elif y == 3:
                    bp[x, y] = LACQUER_SPEC
                elif y == 4:
                    bp[x, y] = LACQUER_MID
                else:
                    bp[x, y] = LACQUER_DEEP

    # Braided Turquoise Sageo Cord & Suspension Loop [96..108, 10..16] (ZERO GLOW)
    for y in range(10, 16):
        for x in range(96, 108):
            braid = ((x + y) % 3)
            if y in (10, 15):
                bp[x, y] = TURQ_AO
            elif braid == 0:
                bp[x, y] = TURQ_BRIGHT
            elif braid == 1:
                bp[x, y] = TURQ_MID
            else:
                bp[x, y] = TURQ_DARK

    # Burnished Gold Collars (koiguchi, kojiri, fuchi, kashira) [110..124, 10..18]
    for y in range(10, 18):
        for x in range(110, 124):
            if y in (10, 17) or x in (110, 123):
                bp[x, y] = GOLD_SHADOW if y == 17 else GOLD_DARK
            elif y in (11, 12):
                bp[x, y] = GOLD_SPEC if ((x + y) % 2 == 0) else GOLD_BRIGHT
            else:
                bp[x, y] = GOLD_MID if ((x + y) % 3 != 0) else GOLD_DARK

    # Octagonal Golden Tsuba [96..108, 18..30] (matched to typhoon_whisper burnished gold!)
    for dy in range(12):
        for dx in range(12):
            x, y = 96 + dx, 18 + dy
            rim = dy in (0, 11) or dx in (0, 11)
            groove = dy in (2, 9)
            if rim:
                bp[x, y] = GOLD_SPEC if dy == 0 else (GOLD_SHADOW if dy == 11 else GOLD_BRIGHT)
            elif groove:
                bp[x, y] = GOLD_UMBRA
            elif dy in (4, 5, 6, 7):
                bp[x, y] = GOLD_BRIGHT if ((dx + dy) % 2 == 0) else GOLD_MID
            else:
                bp[x, y] = GOLD_MID

    # Horizontal Sky-Blue Diamond-Wrapped Tsuka [110..126, 20..28] (matched 1:1 to typhoon_whisper!)
    for dx in range(16):
        phase = dx % 4
        for dy in range(6):
            x, y = 110 + dx, 20 + dy
            if dy in (0, 5):
                bp[x, y] = ITO_SHADOW if phase in (1, 2) else ITO_MID
            elif phase in (0, 3):
                # Sky-blue silk X-crossover knot
                bp[x, y] = ITO_SPEC if dy in (2, 3) else ITO_SKY
            else:
                # Dark navy rayskin diamond center
                bp[x, y] = SAME_NAVY if dy in (2, 3) else ITO_SKY
        for y_cap in (26, 27):
            bp[110 + dx, y_cap] = ITO_SHADOW

    # Subtle golden menuki inside middle tsuka diamond
    bp[117, 22] = GOLD_BRIGHT
    bp[118, 23] = GOLD_MID

    base_path = ARMOR_TEX_DIR / "wind_ronin_armor.png"
    glow_path = ARMOR_TEX_DIR / "wind_ronin_armor_glowmask.png"
    base.save(base_path, "PNG")
    glow.save(glow_path, "PNG")
    print(f"[OK] Generated {base_path.name} ({base.size}) and {glow_path.name} ({glow.size})")


def draw_sprite_from_grid(grid: list[str], palette: dict[str, tuple[int, int, int, int]], out_path: Path) -> None:
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            if ch != ".":
                px[x, y] = palette[ch]
    img.save(out_path, "PNG")
    print(f"[OK] Generated 2D icon {out_path.name} (16x16)")


def generate_2d_item_icons() -> None:
    ITEM_TEX_DIR.mkdir(parents=True, exist_ok=True)

    P = {
        "K": (18, 22, 32, 255),
        "D": (34, 40, 54, 255),
        "s": (116, 88, 48, 255),
        "S": (162, 128, 74, 255),
        "B": (204, 168, 104, 255),
        "L": (236, 204, 140, 255),
        "n": (24, 32, 58, 255),
        "N": (42, 54, 92, 255),
        "I": (64, 80, 126, 255),
        "w": (182, 196, 212, 255),
        "W": (238, 244, 250, 255),
        "t": (26, 118, 134, 255),
        "T": (56, 178, 194, 255),
        "C": (98, 238, 255, 255),
        "E": (196, 253, 255, 255),
        "g": (140, 96, 24, 255),
        "G": (214, 164, 52, 255),
        "Y": (250, 216, 102, 255),
        "h": (28, 32, 40, 255),
        "H": (48, 54, 66, 255),
        "P": (70, 78, 94, 255),
        "m": (84, 102, 122, 255),
        "M": (152, 176, 198, 255),
        "A": (212, 234, 248, 255),
    }

    helmet_grid = [
        "................",
        ".......ss.......",
        "......sLLs......",
        ".....sBLBLs.....",
        "....sLBLBLBs....",
        "...sBLBSBLBSs...",
        "..sLBLGYGBSLBs..",
        ".sBSBLGCEGSBSBs.",
        "sSSSSSSSSSSSSSSs",
        ".ssKKKKKKKKKKss.",
        "...tT......Tt...",
        "....tC....Ct....",
        ".....tTCCTt.....",
        "....tC.tt.Ct....",
        "...tE......Et...",
        "................",
    ]
    draw_sprite_from_grid(helmet_grid, P, ITEM_TEX_DIR / "wind_ronin_helmet.png")

    chest_grid = [
        "................",
        "..nnnn....KKKK..",
        ".nNIINn..KDDDDK.",
        "nNIIWwWnKDPPPPDK",
        "nNIIWwWnnKGGGGK.",
        "nNIInWwWnKDDDDK.",
        "nNnn.nWwNKGYYGK.",
        "wwn..nWwINGDDDK.",
        ".K...nWwNnKKKK..",
        "....nNWnnNIn....",
        "....nNnnnnNn....",
        "....tTTTTTTt....",
        "....tTCEECTt....",
        "....nNtTCtnNn...",
        "....nnnnTCnnn...",
        "........tC......",
    ]
    draw_sprite_from_grid(chest_grid, P, ITEM_TEX_DIR / "wind_ronin_chestplate.png")

    leggings_grid = [
        "................",
        "....KKKKKKKK....",
        "....hHPHPPHh....",
        "....hHPHPPHh....",
        "...KhHPHPPHhK...",
        "...KhHPkhPHhK...",
        "...hHHP..PHHh...",
        "..hHHPh..hPHHh..",
        "..hHHP....PHHh..",
        "..hWWh....hWWh..",
        ".hWwwWh..hWwwWh.",
        ".hWwWPh..hPWwWh.",
        ".hHWWPh..hPWWHh.",
        ".hHHPHh..hHPHHh.",
        ".KKKKKK..KKKKKK.",
        "................",
    ]
    P["k"] = P["K"]
    draw_sprite_from_grid(leggings_grid, P, ITEM_TEX_DIR / "wind_ronin_leggings.png")

    boots_grid = [
        "................",
        "................",
        "..KKKK....KKKK..",
        "..KWWK....KWWK..",
        "..KwwK....KwwK..",
        "..tTTtK..KtTTtK.",
        "..tCCtC..CtCCtC.",
        "..KWWK....KWWK..",
        ".KWwwK...KWwwK..",
        "KWwsWK..KWwsWK..",
        "KWkWWK..KWkWWK..",
        "sSBBBSs.sSBBBSs.",
        "sssssss.sssssss.",
        "................",
        "................",
        "................",
    ]
    draw_sprite_from_grid(boots_grid, P, ITEM_TEX_DIR / "wind_ronin_boots.png")

    katana_icon_grid = [
        "..............CE",
        ".............CAE",
        "............CAmC",
        "...........CEAm.",
        "..........CAMm..",
        ".........CEAm...",
        "........CAMm....",
        ".......CEAm.....",
        "......CAMm......",
        "...ggCEAm.......",
        "...gYYYm........",
        "..nCTYGg........",
        ".nTCngg.........",
        "gCTn............",
        "YGg.............",
        "gg..............",
    ]
    draw_sprite_from_grid(katana_icon_grid, P, ITEM_TEX_DIR / "typhoon_whisper_icon.png")

    gale_core_grid = [
        "......tCCt......",
        "....ttCEEETt....",
        "...tCEW..WECt...",
        "..tCW..tt..WCt..",
        ".tCE.tGGGGt.ECt.",
        ".CE.tGYEEYGt.EC.",
        "tC..GECWWCEG..Ct",
        "CE..GEWWWWWG..EC",
        "CE..GWWEEWWG..EC",
        "tC..GECWWCEG..Ct",
        ".CE.tGYEEYGt.EC.",
        ".tCE.tGGGGt.ECt.",
        "..tCW..tt..WCt..",
        "...tCEW..WECt...",
        "....ttCEEETt....",
        "......tCCt......",
    ]
    draw_sprite_from_grid(gale_core_grid, P, ITEM_TEX_DIR / "gale_core.png")


if __name__ == "__main__":
    generate_armor_textures()
    generate_2d_item_icons()
