#!/usr/bin/env python3
"""
build_ember_ranger_armor.py - AAA 3D GeckoLib 4.8.5 armor generator for
Set 3: Atuendo del Montaraz de la Brasa (Ember Ranger Armor).

Clean, watertight sculpted forest-and-ember ranger geometry verified for
Blockbench and GeckoLib 4.8.5:
  - Watertight sculpted peaked hood (>= 9.6 px interior hair clearance, zero
    edge slits, smooth hugged rear drape toward neck).
  - Contoured charcoal face mask + embroidered pine scarf + 2 natural
    down-back cascading scarf tails (~28 deg from vertical, offset right-rear
    clear of the quiver).
  - Clean tailored mahogany jerkin with crossed baldric straps and a 2-layer
    3D burnished-bronze diamond chest brooch housing a proud glowing ember gem.
  - 3 long continuous thin (0.30 px) staggered asymmetric half-cape panels
    (zero mid-height shingle seams) with non-repeating charred-ash & ember hem.
  - Diagonal 3D mahogany quiver + 5 ivory-fletched ember arrows seated 100%
    OUTSIDE (+Z) on top of the cape.
  - Full opaque sleeves on both arms, flush 3-plate laminated right pauldron
    (no gap, no protruding fang), tight gap-free archer bracers over ivory wraps,
    and tall dark boots with bronze/ivory trim and sleek ember inlays.

Generates:
  - src/main/resources/assets/elemental_regalia/geo/armor/ember_ranger_armor.geo.json
  - src/main/resources/assets/elemental_regalia/textures/armor/ember_ranger_armor.png (128x128)
  - src/main/resources/assets/elemental_regalia/textures/armor/ember_ranger_armor_glowmask.png (128x128)
"""

from __future__ import annotations

import json
import math
from pathlib import Path
from typing import Any, Tuple

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "elemental_regalia"
GEO_OUT = ASSETS / "geo" / "armor" / "ember_ranger_armor.geo.json"
TEX_OUT = ASSETS / "textures" / "armor" / "ember_ranger_armor.png"
GLOW_OUT = ASSETS / "textures" / "armor" / "ember_ranger_armor_glowmask.png"

TEX_W = 128
TEX_H = 128

RGBA = Tuple[int, int, int, int]
UVRect = Tuple[int, int, int, int]


# ---------------------------------------------------------------------------
# Color & Numeric Helpers
# ---------------------------------------------------------------------------
def r4(val: float) -> float:
    out = round(float(val), 4)
    return 0.0 if abs(out) < 1e-9 else out


def clamp(v: float, lo: int = 0, hi: int = 255) -> int:
    return int(max(lo, min(hi, round(v))))


def hex_rgba(h: str, a: int = 255) -> RGBA:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def lerp_rgb(c1: RGBA, c2: RGBA, t: float, a: int = 255) -> RGBA:
    t = max(0.0, min(1.0, t))
    return (
        clamp(c1[0] + (c2[0] - c1[0]) * t),
        clamp(c1[1] + (c2[1] - c1[1]) * t),
        clamp(c1[2] + (c2[2] - c1[2]) * t),
        a,
    )


def weave_noise(x: int, y: int) -> float:
    """Organic linen/cloth micro-weave in [-1.0, +1.0], zero harsh stripes."""
    h = ((x * 73856093) ^ (y * 19349663)) & 0xFFFF
    n1 = (h / 65535.0) * 2.0 - 1.0
    cross = 0.28 if ((x % 2) ^ (y % 2)) else -0.28
    return 0.62 * n1 + 0.38 * cross


# ---------------------------------------------------------------------------
# High-Contrast Forest & Ember AAA Palette
# ---------------------------------------------------------------------------
# 1. Deep Forest Pine Cloth (#16241B -> #24382A)
PINE_AO    = hex_rgba("#0D1711")
PINE_DEEP  = hex_rgba("#16241B")
PINE_BASE  = hex_rgba("#1E3125")
PINE_MID   = hex_rgba("#24382A")
PINE_LIGHT = hex_rgba("#33503C")
PINE_RIM   = hex_rgba("#486D53")

# 2. Deep Charcoal-Obsidian Cloth (#181B1F)
CHAR_AO    = hex_rgba("#0D0F12")
CHAR_DEEP  = hex_rgba("#14171B")
CHAR_BASE  = hex_rgba("#181B1F")
CHAR_MID   = hex_rgba("#252A31")
CHAR_LIGHT = hex_rgba("#363D47")

# 3. Rich Mahogany Leather (#4A2816 -> #6B3C22) — crisp bevels, ZERO stitch dots
MAHO_AO    = hex_rgba("#210F07")
MAHO_DEEP  = hex_rgba("#351A0D")
MAHO_BASE  = hex_rgba("#4A2816")
MAHO_MID   = hex_rgba("#5C331D")
MAHO_LIGHT = hex_rgba("#6B3C22")
MAHO_SPEC  = hex_rgba("#8A5030")

# 4. Very Dark Boot/Strap Mahogany + Charcoal Sole
BOOT_AO    = hex_rgba("#140904")
BOOT_DEEP  = hex_rgba("#231108")
BOOT_BASE  = hex_rgba("#331A0D")
BOOT_MID   = hex_rgba("#462514")
BOOT_LIGHT = hex_rgba("#5C321C")
SOLE_DEEP  = hex_rgba("#110C09")
SOLE_BASE  = hex_rgba("#1D1612")
SOLE_LIGHT = hex_rgba("#2E241E")

# 5. Aged Bone / Ivory Contrast Accent (#DDD0B8 with #B4A58C folds — crisp light pop!)
BONE_AO    = hex_rgba("#9A8B74")
BONE_SHADE = hex_rgba("#B4A58C")
BONE_MID   = hex_rgba("#CFC1A9")
BONE_BASE  = hex_rgba("#DDD0B8")
BONE_LIGHT = hex_rgba("#F5ECDB")

# 6. Burnished Hunter Bronze & Blued Steel Hardware
BRONZE_AO    = hex_rgba("#3D2810")
BRONZE_DARK  = hex_rgba("#6A491E")
BRONZE_BASE  = hex_rgba("#996D33")
BRONZE_LIGHT = hex_rgba("#C4924B")
BRONZE_SPEC  = hex_rgba("#E8C27C")

STEEL_AO   = hex_rgba("#1E2329")
STEEL_BASE = hex_rgba("#3C444F")
STEEL_HIGH = hex_rgba("#6E7B8C")

# 7. Charred Ash, Frosted Glass, Cork, Arrow Shaft
ASH_DARK    = hex_rgba("#121215")
ASH_MID     = hex_rgba("#222024")
SHAFT_DARK  = hex_rgba("#27160C")
SHAFT_LIGHT = hex_rgba("#492B18")
GLASS_DEEP  = hex_rgba("#242D33")
GLASS_MID   = hex_rgba("#5C6F7A")
GLASS_LIGHT = hex_rgba("#A6BCC7")
CORK_DARK   = hex_rgba("#4F351F")
CORK_LIGHT  = hex_rgba("#7C5634")

# 8. Elemental Magma-Ember Glowmask Palette (#FF4D00 -> #FF8C1A -> #FFE3A3)
EMBER_SCORCH = hex_rgba("#9E2200")
EMBER_DEEP   = hex_rgba("#D63800")
EMBER_BASE   = hex_rgba("#FF4D00")
EMBER_BRIGHT = hex_rgba("#FF8C1A")
EMBER_CORE   = hex_rgba("#FFE3A3")


# ---------------------------------------------------------------------------
# Procedural AAA Pixel-Art Canvas
# ---------------------------------------------------------------------------
class TextureCanvas:
    def __init__(self, width: int = TEX_W, height: int = TEX_H) -> None:
        self.w = width
        self.h = height
        self.base = Image.new("RGBA", (width, height), (0, 0, 0, 0))
        self.glow = Image.new("RGBA", (width, height), (0, 0, 0, 0))
        self.bp = self.base.load()
        self.gp = self.glow.load()

    def px(self, x: int, y: int, color: RGBA) -> None:
        if 0 <= x < self.w and 0 <= y < self.h:
            self.bp[x, y] = color

    def gpx(self, x: int, y: int, color: RGBA) -> None:
        if 0 <= x < self.w and 0 <= y < self.h:
            cur = self.gp[x, y]
            if color[3] >= cur[3]:
                self.gp[x, y] = color

    def fill_pine_cloth(
        self,
        u: int,
        v: int,
        w: int,
        h: int,
        *,
        fold_freq: float = 0.55,
        fold_phase: float = 0.4,
        horizontal_folds: bool = False,
        top_ao: bool = False,
        dark_border: bool = True,
        ivory_trim_bottom: bool = False,
        bronze_trim_edge: bool = False,
    ) -> None:
        for dy in range(h):
            vn = dy / max(1, h - 1)
            for dx in range(w):
                x, y = u + dx, v + dy
                if horizontal_folds:
                    fold = math.sin(dy * fold_freq + dx * 0.12 + fold_phase) * 0.5 + 0.5
                    grad = 0.14 + 0.54 * fold + 0.24 * (1.0 - vn)
                else:
                    fold = math.sin(dx * fold_freq + dy * 0.09 + fold_phase) * 0.5 + 0.5
                    grad = 0.14 + 0.50 * fold + 0.28 * (1.0 - vn)

                grad = max(0.0, min(1.0, grad + weave_noise(x, y) * 0.08))
                if grad < 0.34:
                    c = lerp_rgb(PINE_DEEP, PINE_BASE, grad / 0.34)
                elif grad < 0.72:
                    c = lerp_rgb(PINE_BASE, PINE_MID, (grad - 0.34) / 0.38)
                else:
                    c = lerp_rgb(PINE_MID, PINE_LIGHT, (grad - 0.72) / 0.28)

                if top_ao and dy <= 1:
                    c = lerp_rgb(c, PINE_AO, 0.78 if dy == 0 else 0.42)
                if dark_border and (dx == 0 or dx == w - 1 or dy == h - 1):
                    c = lerp_rgb(c, PINE_AO, 0.65)
                elif dark_border and dy == 0 and not top_ao:
                    c = lerp_rgb(c, PINE_RIM, 0.30)
                self.px(x, y, c)

        if ivory_trim_bottom and h >= 5:
            ty = v + h - 2
            for dx in range(1, w - 1):
                self.px(u + dx, ty, BONE_MID if dx % 2 == 0 else BRONZE_BASE)
                self.px(u + dx, ty - 1, PINE_AO)

        if bronze_trim_edge and w >= 5:
            for dy in range(1, h - 1):
                self.px(u + 1, v + dy, BRONZE_BASE if dy % 2 == 0 else BONE_SHADE)
                self.px(u + 2, v + dy, PINE_AO)

    def fill_charcoal_cloth(
        self,
        u: int,
        v: int,
        w: int,
        h: int,
        *,
        horizontal_wraps: bool = False,
        top_ao: bool = False,
    ) -> None:
        for dy in range(h):
            vn = dy / max(1, h - 1)
            for dx in range(w):
                un = dx / max(1, w - 1)
                x, y = u + dx, v + dy
                if horizontal_wraps:
                    curve = abs(un - 0.5) * 1.1
                    fold = math.sin((dy - curve * 1.2) * 1.15) * 0.5 + 0.5
                    t = 0.14 + 0.46 * fold + 0.26 * (1.0 - abs(un - 0.5) * 1.15) * (1.0 - vn * 0.4)
                else:
                    fold = math.sin(dx * 0.68 + 0.35) * 0.5 + 0.5
                    t = 0.16 + 0.46 * fold + 0.26 * (1.0 - vn)
                t = max(0.0, min(1.0, t + weave_noise(x, y) * 0.06))
                if t < 0.45:
                    c = lerp_rgb(CHAR_DEEP, CHAR_BASE, t / 0.45)
                elif t < 0.80:
                    c = lerp_rgb(CHAR_BASE, CHAR_MID, (t - 0.45) / 0.35)
                else:
                    c = lerp_rgb(CHAR_MID, CHAR_LIGHT, (t - 0.80) / 0.20)
                if top_ao and dy <= 1:
                    c = lerp_rgb(c, CHAR_AO, 0.78 if dy == 0 else 0.40)
                if dx in (0, w - 1) or dy == h - 1:
                    c = CHAR_AO
                self.px(x, y, c)

    def fill_mahogany_leather(
        self,
        u: int,
        v: int,
        w: int,
        h: int,
        *,
        dark_boot: bool = False,
        cylindrical: bool = False,
        top_overlap_ao: bool = False,
        center_seam: bool = False,
        bronze_rivets: bool = False,
        bronze_lower_rim: bool = False,
    ) -> None:
        c_ao    = BOOT_AO    if dark_boot else MAHO_AO
        c_deep  = BOOT_DEEP  if dark_boot else MAHO_DEEP
        c_base  = BOOT_BASE  if dark_boot else MAHO_BASE
        c_mid   = BOOT_MID   if dark_boot else MAHO_MID
        c_light = BOOT_LIGHT if dark_boot else MAHO_LIGHT
        c_spec  = BOOT_LIGHT if dark_boot else MAHO_SPEC

        for dy in range(h):
            vn = dy / max(1, h - 1)
            for dx in range(w):
                un = dx / max(1, w - 1)
                x, y = u + dx, v + dy

                if top_overlap_ao and dy in (0, 1) and h >= 5:
                    c = c_ao if dy == 0 else c_deep
                elif dy == 0 and h >= 3:
                    c = c_spec if dx < w - 1 else c_mid
                elif dy == h - 1 and h >= 3:
                    c = c_ao
                elif dx == 0 and w >= 3:
                    c = lerp_rgb(c_mid, c_spec, 0.45 * (1.0 - vn))
                elif dx == w - 1 and w >= 3:
                    c = c_ao
                else:
                    if cylindrical:
                        cyl = max(0.0, 1.0 - abs(un - 0.34) * 1.55)
                        t = 0.14 + 0.56 * cyl + 0.24 * (1.0 - vn)
                    else:
                        diag = math.exp(-((un * 0.78 + vn * 0.62 - 0.44) ** 2) / 0.16)
                        t = 0.12 + 0.54 * (1.0 - vn) + 0.28 * diag
                    if t < 0.35:
                        c = lerp_rgb(c_deep, c_base, t / 0.35)
                    elif t < 0.72:
                        c = lerp_rgb(c_base, c_mid, (t - 0.35) / 0.37)
                    else:
                        c = lerp_rgb(c_mid, c_light, (t - 0.72) / 0.28)
                self.px(x, y, c)

        if center_seam and w >= 6 and h >= 6:
            mid = w // 2
            for dy in range(1, h - 1):
                self.px(u + mid - 1, v + dy, c_deep)
                self.px(u + mid, v + dy, lerp_rgb(c_mid, c_spec, 0.45))

        if bronze_lower_rim and h >= 5:
            for dx in range(1, w - 1):
                self.px(u + dx, v + h - 2, BRONZE_BASE if dx % 2 == 0 else BRONZE_LIGHT)

        if bronze_rivets and w >= 6 and h >= 5:
            y_top = 2 if top_overlap_ao else 1
            for rx, ry in (
                (u + 1, v + y_top),
                (u + w - 2, v + y_top),
                (u + 1, v + h - 2),
                (u + w - 2, v + h - 2),
            ):
                self.px(rx, ry, BRONZE_LIGHT)

    def fill_ivory_wraps(self, u: int, v: int, w: int, h: int, *, top_ao: bool = True) -> None:
        for dy in range(h):
            vn = dy / max(1, h - 1)
            for dx in range(w):
                x, y = u + dx, v + dy
                if top_ao and dy == 0:
                    c = BONE_SHADE
                elif dy == h - 1:
                    c = BONE_SHADE
                else:
                    band = (dy + (1 if dx >= w // 2 else 0)) % 3
                    wn = weave_noise(x, y) * 0.10
                    if band == 0:
                        c = lerp_rgb(BONE_LIGHT, BONE_BASE, 0.25 + max(0.0, wn))
                    elif band == 1:
                        c = lerp_rgb(BONE_BASE, BONE_MID, 0.35 + max(0.0, -wn))
                    else:
                        c = lerp_rgb(BONE_MID, BONE_SHADE, 0.72)
                    c = lerp_rgb(c, BONE_SHADE, vn * 0.14)
                if dx in (0, w - 1):
                    c = lerp_rgb(c, BONE_AO, 0.26)
                self.px(x, y, c)

    def fill_bone_fang(self, u: int, v: int, w: int, h: int) -> None:
        for dy in range(h):
            vn = dy / max(1, h - 1)
            for dx in range(w):
                un = dx / max(1, w - 1)
                c = lerp_rgb(BONE_SHADE, BONE_LIGHT, 1.0 - vn * 0.78)
                if dx == 0:
                    c = lerp_rgb(c, BONE_LIGHT, 0.35)
                elif dx == w - 1 or dy == h - 1:
                    c = lerp_rgb(c, BONE_AO, 0.65)
                elif un < 0.35 and vn < 0.65:
                    c = lerp_rgb(c, BONE_LIGHT, 0.30)
                self.px(u + dx, v + dy, c)

    def fill_metal(self, u: int, v: int, w: int, h: int, *, steel: bool = False) -> None:
        c0 = STEEL_AO   if steel else BRONZE_AO
        c1 = STEEL_BASE if steel else BRONZE_DARK
        c2 = STEEL_HIGH if steel else BRONZE_BASE
        c3 = STEEL_HIGH if steel else BRONZE_LIGHT
        c4 = BONE_LIGHT if steel else BRONZE_SPEC
        for dy in range(h):
            vn = dy / max(1, h - 1)
            for dx in range(w):
                un = dx / max(1, w - 1)
                if dy == 0 and h >= 2:
                    c = c4 if dx < w - 1 else c3
                elif dy == h - 1 or dx == w - 1:
                    c = c0
                elif dx == 0:
                    c = c3
                else:
                    t = 0.18 + 0.54 * (1.0 - vn) + 0.24 * (1.0 - abs(un - 0.35))
                    c = lerp_rgb(c1, c3 if not steel else c2, t)
                self.px(u + dx, v + dy, c)


# ---------------------------------------------------------------------------
# Atlas Painting + Balanced Head-to-Toe Glowmask (~255 emissive px!)
# ---------------------------------------------------------------------------
def paint_atlas() -> Tuple[TextureCanvas, dict[str, UVRect]]:
    cv = TextureCanvas(TEX_W, TEX_H)
    uv: dict[str, UVRect] = {}
    used: list[Tuple[str, int, int, int, int]] = []

    def reg(name: str, u: int, v: int, w: int, h: int) -> UVRect:
        assert 0 <= u and 0 <= v and u + w <= TEX_W and v + h <= TEX_H, f"UV OOB {name}"
        for oname, ou, ov, ow, oh in used:
            if not (u + w <= ou or ou + ow <= u or v + h <= ov or ov + oh <= v):
                raise AssertionError(f"UV overlap between {name} and {oname}")
        used.append((name, u, v, w, h))
        uv[name] = (u, v, w, h)
        return (u, v, w, h)

    # =========================================================================
    # ROW 0 (v=0..18): HOOD, SCARF, VERTICAL SCARF TAILS, MASK, HARDWARE
    # =========================================================================
    r = reg("hood_cloth", 0, 0, 16, 16)
    cv.fill_pine_cloth(*r, fold_freq=0.52, fold_phase=0.3, dark_border=True)

    r = reg("hood_lining", 18, 0, 10, 10)
    for dy in range(r[3]):
        t = dy / max(1, r[3] - 1)
        for dx in range(r[2]):
            cv.px(r[0] + dx, r[1] + dy, lerp_rgb(PINE_AO, PINE_DEEP, t * 0.55))

    r = reg("hood_cowl_rim", 30, 0, 12, 14)
    cv.fill_pine_cloth(*r, fold_freq=0.78, fold_phase=0.6, horizontal_folds=True, bronze_trim_edge=True)

    # GLOW #1: Hood Front Peak Ember Rune Crest (8x8 -> 18 glowing px)
    r = reg("hood_ember_crest", 44, 0, 8, 8)
    u0, v0 = r[0], r[1]
    cv.fill_metal(*r)
    crest_glow = {
        (3, 1): EMBER_BASE, (4, 1): EMBER_BASE,
        (2, 2): EMBER_BASE, (3, 2): EMBER_BRIGHT, (4, 2): EMBER_BRIGHT, (5, 2): EMBER_BASE,
        (2, 3): EMBER_BRIGHT, (3, 3): EMBER_CORE, (4, 3): EMBER_CORE, (5, 3): EMBER_BRIGHT,
        (2, 4): EMBER_BASE, (3, 4): EMBER_BRIGHT, (4, 4): EMBER_BRIGHT, (5, 4): EMBER_BASE,
        (3, 5): EMBER_BASE, (4, 5): EMBER_BASE,
        (3, 6): EMBER_DEEP, (4, 6): EMBER_DEEP,
    }
    for (dx, dy), col in crest_glow.items():
        cv.px(u0 + dx, v0 + dy, col)
        cv.gpx(u0 + dx, v0 + dy, col)

    r = reg("face_mask", 54, 0, 16, 10)
    cv.fill_charcoal_cloth(*r, horizontal_wraps=True)

    r = reg("neck_scarf", 72, 0, 18, 10)
    cv.fill_pine_cloth(*r, fold_freq=1.15, fold_phase=0.5, horizontal_folds=True, ivory_trim_bottom=True)

    # Vertical Hanging Scarf Tail Upper Cloth (8x12) — dark pine with vertical bronze/ivory edge trim
    r = reg("scarf_tail_base", 92, 0, 8, 12)
    cv.fill_pine_cloth(*r, fold_freq=0.75, horizontal_folds=False, bronze_trim_edge=True)

    # GLOW #2: Vertical Hanging Scarf Tail Ember Tip (8x10 -> ~28 glowing px!)
    # Oriented top->bottom so hanging ribbon ends naturally in a forked glowing ember tip!
    r = reg("scarf_tail_tip", 102, 0, 8, 10)
    u0, v0 = r[0], r[1]
    cv.fill_pine_cloth(*r, fold_freq=0.85, dark_border=False)
    for dy in range(10):
        for dx in range(8):
            in_notch = (dy >= 7 and dx in (3, 4))
            if in_notch:
                cv.px(u0 + dx, v0 + dy, (0, 0, 0, 0))
                continue
            if dy == 4:
                cv.px(u0 + dx, v0 + dy, ASH_MID if dx % 2 == 0 else ASH_DARK)
            elif dy == 5:
                if 1 <= dx <= 6:
                    cv.px(u0 + dx, v0 + dy, EMBER_SCORCH)
                    cv.gpx(u0 + dx, v0 + dy, (EMBER_BASE[0], EMBER_BASE[1], EMBER_BASE[2], 180))
                else:
                    cv.px(u0 + dx, v0 + dy, ASH_DARK)
            elif dy == 6:
                col = EMBER_BRIGHT if dx in (2, 5) else EMBER_BASE
                cv.px(u0 + dx, v0 + dy, col)
                cv.gpx(u0 + dx, v0 + dy, col)
            elif dy == 7:
                col = EMBER_CORE if dx in (2, 5) else EMBER_BRIGHT
                cv.px(u0 + dx, v0 + dy, col)
                cv.gpx(u0 + dx, v0 + dy, col)
            elif dy == 8:
                if dx in (1, 2, 5, 6):
                    col = EMBER_CORE if dx in (2, 5) else EMBER_BRIGHT
                    cv.px(u0 + dx, v0 + dy, col)
                    cv.gpx(u0 + dx, v0 + dy, col)
                else:
                    cv.px(u0 + dx, v0 + dy, (0, 0, 0, 0))
            elif dy == 9:
                if dx in (2, 5):
                    cv.px(u0 + dx, v0 + dy, EMBER_BASE)
                    cv.gpx(u0 + dx, v0 + dy, EMBER_BASE)
                else:
                    cv.px(u0 + dx, v0 + dy, (0, 0, 0, 0))

    r = reg("bronze_hardware", 112, 0, 10, 8)
    cv.fill_metal(*r, steel=False)
    for dy in range(2, 6):
        for dx in range(2, 8):
            cv.px(r[0] + dx, r[1] + dy, MAHO_AO)
    for dx in range(2, 6):
        cv.px(r[0] + dx, r[1] + 3, BRONZE_SPEC)

    # Pure Burnished Bronze Bezel Frame (no dark cutout!) for the chest brooch outer mount
    r = reg("bronze_bezel", 112, 10, 10, 10)
    cv.fill_metal(*r, steel=False)
    for dy in range(2, 8):
        for dx in range(2, 8):
            edge = dx in (2, 7) or dy in (2, 7)
            cv.px(r[0] + dx, r[1] + dy, BRONZE_SPEC if edge else BRONZE_BASE)

    r = reg("ivory_fang", 122, 10, 6, 8)
    cv.fill_bone_fang(*r)

    # =========================================================================
    # ROW 1-2 LEFT (u=0..46, v=18..54): CONTINUOUS FULL-LENGTH CAPE BANNER!
    # 3 non-repeating tall vertical strips (10x34 each) so the 3 long 0.30px
    # cloak panels drape seamlessly from shoulder to ash-and-ember ragged hem
    # with ZERO mid-height tile seams!
    # =========================================================================
    r = reg("cape_cloth", 0, 18, 14, 16)
    cv.fill_pine_cloth(*r, fold_freq=0.52, fold_phase=0.5, dark_border=True)

    # GLOW #3: Continuous Full-Length Cape Banner (30x34 -> ~48 glowing px!)
    r = reg("cape_long_banner", 16, 18, 30, 34)
    u0, v0 = r[0], r[1]
    cv.fill_pine_cloth(*r, fold_freq=0.46, fold_phase=0.3, top_ao=True, dark_border=False)
    tear_cuts = [
        3, 2, 1, 2, 4, 3, 2, 1, 0, 1,
        3, 4, 2, 1, 2, 0, 1, 2, 4, 3,
        1, 0, 1, 3, 4, 2, 1, 2, 3, 2,
    ]
    for dx in range(30):
        cut = tear_cuts[dx]
        bot = 33 - cut
        if bot - 3 >= 0:
            cv.px(u0 + dx, v0 + bot - 3, PINE_AO)
        if bot - 2 >= 0:
            cv.px(u0 + dx, v0 + bot - 2, ASH_MID if dx % 2 == 0 else PINE_AO)
        if bot - 1 >= 0:
            cv.px(u0 + dx, v0 + bot - 1, ASH_DARK)
        if bot >= 0:
            if dx % 4 == 1:
                cv.px(u0 + dx, v0 + bot, EMBER_BASE)
                cv.gpx(u0 + dx, v0 + bot, EMBER_BASE)
            elif dx % 8 == 5:
                cv.px(u0 + dx, v0 + bot, EMBER_BRIGHT)
                cv.gpx(u0 + dx, v0 + bot, EMBER_BRIGHT)
            elif dx % 4 == 2:
                cv.px(u0 + dx, v0 + bot, EMBER_SCORCH)
                cv.gpx(u0 + dx, v0 + bot, (EMBER_BASE[0], EMBER_BASE[1], EMBER_BASE[2], 175))
            else:
                cv.px(u0 + dx, v0 + bot, ASH_DARK)
        for dy in range(bot + 1, 34):
            cv.px(u0 + dx, v0 + dy, (0, 0, 0, 0))

    # 3 Refined Ember-Flame Motifs near the lower hem (one per cloak panel, ZERO repetition!)
    ember_swirls = [
        # Panel 1 motif (u+2..7, y=24..28)
        (4, 26, EMBER_BASE), (5, 25, EMBER_BRIGHT), (6, 24, EMBER_CORE),
        (6, 25, EMBER_BRIGHT), (7, 26, EMBER_BASE), (5, 27, EMBER_DEEP),
        # Panel 2 motif (u+12..17, y=23..28)
        (13, 25, EMBER_BASE), (14, 24, EMBER_BRIGHT), (15, 23, EMBER_CORE),
        (15, 24, EMBER_BRIGHT), (16, 25, EMBER_BASE), (14, 26, EMBER_BASE), (13, 27, EMBER_DEEP),
        # Panel 3 motif (u+22..27, y=24..28)
        (23, 26, EMBER_BASE), (24, 25, EMBER_BRIGHT), (25, 24, EMBER_CORE),
        (25, 25, EMBER_BRIGHT), (26, 26, EMBER_BASE), (24, 27, EMBER_DEEP),
    ]
    for sx, sy, col in ember_swirls:
        for ox, oy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            if 0 <= sx + ox < 30 and 0 <= sy + oy < 31:
                if cv.gp[u0 + sx + ox, v0 + sy + oy][3] == 0 and cv.bp[u0 + sx + ox, v0 + sy + oy][3] > 0:
                    cv.px(u0 + sx + ox, v0 + sy + oy, ASH_DARK)
    for sx, sy, col in ember_swirls:
        cv.px(u0 + sx, v0 + sy, col)
        cv.gpx(u0 + sx, v0 + sy, col)

    # Non-repeating full-length vertical slices for the 3 long cape panels + rear coat tail
    uv["cape_panel_1"] = (16, 18, 10, 34)
    uv["cape_panel_2"] = (26, 18, 10, 34)
    uv["cape_panel_3"] = (36, 18, 10, 34)
    uv["coat_tail_hem"] = (20, 34, 18, 18)

    # =========================================================================
    # ROW 1 RIGHT (u=48..128, v=18..38): JERKIN, 2-LAYER CHEST BROOCH, STRAPS, BELT
    # =========================================================================
    r = reg("chest_leather", 48, 18, 16, 16)
    cv.fill_mahogany_leather(*r, center_seam=True)

    r = reg("chest_pec", 66, 18, 12, 12)
    cv.fill_mahogany_leather(*r, bronze_rivets=False)
    for dx in range(2, 10):
        cv.px(r[0] + dx, r[1] + 9, MAHO_DEEP)

    # GLOW #4: 100% Luminous Faceted Ember Chest Gem (8x8 -> 36 glowing px, ZERO black border!)
    # Sits proud inside the burnished bronze diamond bezel so it NEVER renders dark in Blockbench!
    r = reg("chest_ember_gem", 80, 18, 8, 8)
    u0, v0 = r[0], r[1]
    for dy in range(8):
        for dx in range(8):
            dist = max(abs(dx - 3.5), abs(dy - 3.5))
            if dist <= 1.1:
                col = EMBER_CORE
            elif dist <= 2.1:
                col = EMBER_BRIGHT
            elif dist <= 3.0:
                col = EMBER_BASE
            else:
                col = BRONZE_SPEC if (dx == 0 or dy == 0) else BRONZE_BASE
            cv.px(u0 + dx, v0 + dy, col)
            if dist <= 3.0:
                cv.gpx(u0 + dx, v0 + dy, col)

    r = reg("under_tunic", 90, 18, 10, 12)
    cv.fill_charcoal_cloth(*r)

    r = reg("leather_strap", 102, 18, 8, 16)
    cv.fill_mahogany_leather(*r, dark_boot=False)
    for ry in (4, 8, 12):
        cv.px(r[0] + 3, r[1] + ry, MAHO_AO)
        cv.px(r[0] + 4, r[1] + ry, BRONZE_BASE)

    r = reg("belt_pouch", 112, 22, 10, 10)
    cv.fill_mahogany_leather(*r, dark_boot=False)
    for dx in range(1, 9):
        cv.px(r[0] + dx, r[1] + 4, MAHO_AO)
        cv.px(r[0] + dx, r[1] + 3, MAHO_SPEC)
    cv.px(r[0] + 4, r[1] + 4, BRONZE_LIGHT)
    cv.px(r[0] + 5, r[1] + 4, BRONZE_BASE)

    r = reg("field_belt", 66, 31, 18, 6)
    cv.fill_mahogany_leather(*r, dark_boot=True)
    for rx in (4, 9, 13):
        cv.px(r[0] + rx, r[1] + 2, BRONZE_LIGHT)
        cv.px(r[0] + rx, r[1] + 3, BOOT_AO)

    # =========================================================================
    # ROW 2 (v=38..56): PAULDRON PLATES, SOLID OPAQUE SLEEVE, IVORY WRAPS, BRACERS
    # =========================================================================
    r = reg("pauldron_p1", 0, 36, 14, 8)
    cv.fill_mahogany_leather(*r, cylindrical=True, bronze_rivets=True, bronze_lower_rim=True)

    r = reg("pauldron_p2", 0, 46, 14, 8)
    cv.fill_mahogany_leather(*r, cylindrical=True, top_overlap_ao=True, bronze_lower_rim=True)

    r = reg("pauldron_p3", 48, 38, 14, 8)
    cv.fill_mahogany_leather(*r, dark_boot=True, cylindrical=True, top_overlap_ao=True, bronze_lower_rim=True)

    # 100% OPAQUE Charcoal-Pine Upper Sleeve (ZERO alpha cutouts -> ZERO bicep holes!)
    r = reg("arm_sleeve_solid", 48, 48, 12, 12)
    cv.fill_charcoal_cloth(*r, top_ao=True)
    for dx in range(1, 11):
        cv.px(r[0] + dx, r[1] + 10, PINE_MID if dx % 2 == 0 else PINE_BASE)
        cv.px(r[0] + dx, r[1] + 11, PINE_AO)

    # Softened Aged-Ivory Forearm & Shin Linen Wraps (#DDD0B8)
    r = reg("ivory_wraps", 64, 38, 12, 14)
    cv.fill_ivory_wraps(*r, top_ao=True)

    # Right Arm Curved Mahogany Bracer Guard
    r = reg("bracer_guard", 78, 38, 10, 14)
    cv.fill_mahogany_leather(*r, dark_boot=False, cylindrical=True, bronze_rivets=True)
    for by in (3, 10):
        for dx in range(1, 9):
            cv.px(r[0] + dx, r[1] + by, BOOT_AO)

    # GLOW #5: Left Bow-Arm Bracer Guard with Slender Carved Ember Filament (10x14 -> 20 glowing px!)
    r = reg("bracer_ember_guard", 90, 38, 10, 14)
    u0, v0 = r[0], r[1]
    cv.fill_mahogany_leather(*r, dark_boot=True, cylindrical=True, bronze_rivets=True)
    for dy in range(2, 12):
        cv.px(u0 + 3, v0 + dy, BOOT_AO)
        cv.px(u0 + 6, v0 + dy, BOOT_AO)
    filament_pts = [
        (4, 2, EMBER_DEEP), (5, 2, EMBER_DEEP),
        (4, 3, EMBER_BASE), (5, 3, EMBER_BASE),
        (4, 4, EMBER_BRIGHT), (5, 4, EMBER_CORE),
        (4, 5, EMBER_BASE), (5, 5, EMBER_BRIGHT),
        (3, 6, EMBER_BASE), (4, 6, EMBER_CORE), (5, 6, EMBER_CORE), (6, 6, EMBER_BASE),
        (4, 7, EMBER_BRIGHT), (5, 7, EMBER_BASE),
        (4, 8, EMBER_CORE), (5, 8, EMBER_BRIGHT),
        (4, 9, EMBER_BASE), (5, 9, EMBER_BASE),
        (4, 10, EMBER_DEEP), (5, 10, EMBER_DEEP),
    ]
    for dx, dy, col in filament_pts:
        cv.px(u0 + dx, v0 + dy, col)
        cv.gpx(u0 + dx, v0 + dy, col)

    r = reg("strap_band", 102, 38, 12, 4)
    cv.fill_mahogany_leather(*r, dark_boot=True)
    cv.px(r[0] + 5, r[1] + 1, BRONZE_LIGHT)
    cv.px(r[0] + 6, r[1] + 1, BRONZE_BASE)

    r = reg("archer_glove", 102, 44, 12, 6)
    cv.fill_charcoal_cloth(*r, horizontal_wraps=True)
    for dx in range(1, 11):
        cv.px(r[0] + dx, r[1] + 1, BRONZE_DARK if dx % 2 == 0 else MAHO_BASE)

    # =========================================================================
    # ROW 3 (v=56..80): QUIVER, IVORY-FLETCHED EMBER ARROWS, TROUSERS, BOOTS
    # =========================================================================
    r = reg("quiver_body", 0, 56, 12, 18)
    cv.fill_mahogany_leather(*r, cylindrical=True)
    for dy in (5, 12):
        for dx in range(1, 11):
            cv.px(r[0] + dx, r[1] + dy, MAHO_AO)
            cv.px(r[0] + dx, r[1] + dy + 1, BRONZE_BASE)

    r = reg("quiver_rim", 14, 56, 12, 6)
    cv.fill_mahogany_leather(*r, dark_boot=True, cylindrical=True, bronze_lower_rim=True)

    r = reg("arrow_shaft", 28, 56, 4, 12)
    for dy in range(12):
        for dx in range(4):
            cv.px(r[0] + dx, r[1] + dy, SHAFT_LIGHT if dx in (1, 2) else SHAFT_DARK)

    # GLOW #6: Ivory-Fletched Hunter Arrows with Glowing Ember Tips & Rings (~36 glowing px!)
    r = reg("arrow_ivory_fletch", 34, 56, 10, 14)
    u0, v0 = r[0], r[1]
    fletch_hw = [1, 2, 3, 3, 4, 4, 3, 4, 4, 3, 3, 2, 1, 1]
    for dy, hw in enumerate(fletch_hw):
        x_lo = 5 - hw
        x_hi = 5 + hw - 1
        for dx in range(x_lo, x_hi + 1):
            is_spine = dx in (4, 5)
            is_edge = (dx == x_lo or dx == x_hi)
            if is_spine:
                if dy == 0:
                    cv.px(u0 + dx, v0 + dy, EMBER_CORE)
                    cv.gpx(u0 + dx, v0 + dy, EMBER_CORE)
                elif dy == 1:
                    cv.px(u0 + dx, v0 + dy, EMBER_BRIGHT)
                    cv.gpx(u0 + dx, v0 + dy, EMBER_BRIGHT)
                elif dy == 2:
                    cv.px(u0 + dx, v0 + dy, EMBER_BASE)
                    cv.gpx(u0 + dx, v0 + dy, EMBER_BASE)
                elif dy == 11:
                    cv.px(u0 + dx, v0 + dy, EMBER_BRIGHT)
                    cv.gpx(u0 + dx, v0 + dy, EMBER_BRIGHT)
                else:
                    cv.px(u0 + dx, v0 + dy, SHAFT_LIGHT if dy % 2 == 0 else SHAFT_DARK)
                continue

            if dy <= 1:
                col = EMBER_CORE if (dy == 1 and dx in (3, 6)) else EMBER_BRIGHT
                cv.px(u0 + dx, v0 + dy, col)
                cv.gpx(u0 + dx, v0 + dy, col)
            elif dy == 2 and is_edge:
                cv.px(u0 + dx, v0 + dy, EMBER_BRIGHT)
                cv.gpx(u0 + dx, v0 + dy, EMBER_BRIGHT)
            elif 3 <= dy <= 8 and is_edge and dy != 6:
                col = EMBER_BRIGHT if dy <= 4 else EMBER_BASE
                cv.px(u0 + dx, v0 + dy, col)
                cv.gpx(u0 + dx, v0 + dy, (col[0], col[1], col[2], 235 if dy <= 6 else 185))
            elif dy == 11 and abs(dx - 4.5) <= 2.0:
                cv.px(u0 + dx, v0 + dy, EMBER_BASE)
                cv.gpx(u0 + dx, v0 + dy, EMBER_BASE)
            else:
                barb = (dx + dy) % 2
                if abs(dx - 4.5) > 2.2:
                    col = BONE_LIGHT if barb == 0 else BONE_BASE
                else:
                    col = BONE_BASE if barb == 0 else BONE_SHADE
                cv.px(u0 + dx, v0 + dy, col)

    r = reg("trousers_cloth", 46, 62, 16, 18)
    cv.fill_charcoal_cloth(*r, top_ao=True)

    r = reg("knee_pad", 64, 56, 10, 8)
    cv.fill_mahogany_leather(*r, bronze_rivets=True)

    r = reg("boot_shaft", 76, 56, 14, 16)
    cv.fill_mahogany_leather(*r, dark_boot=True, cylindrical=True)

    r = reg("boot_cuff", 92, 56, 14, 6)
    cv.fill_mahogany_leather(*r, dark_boot=True, cylindrical=True)
    for dx in range(1, 13):
        cv.px(r[0] + dx, r[1] + 0, BONE_BASE if dx % 2 == 0 else BRONZE_LIGHT)
        cv.px(r[0] + dx, r[1] + 1, BOOT_AO)

    r = reg("boot_toe", 92, 64, 12, 8)
    cv.fill_mahogany_leather(*r, dark_boot=True, cylindrical=True)

    r = reg("boot_sole", 92, 74, 14, 6)
    for dy in range(6):
        for dx in range(14):
            c = SOLE_LIGHT if dy == 0 else (SOLE_DEEP if dy == 5 or dx % 3 == 0 else SOLE_BASE)
            cv.px(r[0] + dx, r[1] + dy, c)

    # GLOW #7: Sleek Boot Shin-Notch & Heel-Spur Ember Line (8x10 -> 16 glowing px!)
    r = reg("boot_ember_trim", 108, 56, 8, 10)
    u0, v0 = r[0], r[1]
    cv.fill_metal(*r, steel=False)
    for dy in range(1, 9):
        cv.px(u0 + 2, v0 + dy, BOOT_AO)
        cv.px(u0 + 5, v0 + dy, BOOT_AO)
    for dy, col in [
        (1, EMBER_DEEP), (2, EMBER_BASE), (3, EMBER_BRIGHT), (4, EMBER_CORE),
        (5, EMBER_CORE), (6, EMBER_BRIGHT), (7, EMBER_BASE), (8, EMBER_DEEP),
    ]:
        for dx in (3, 4):
            cv.px(u0 + dx, v0 + dy, col)
            cv.gpx(u0 + dx, v0 + dy, col)

    r = reg("knife_sheath", 108, 68, 8, 10)
    cv.fill_mahogany_leather(*r, dark_boot=False, bronze_lower_rim=True)
    for dy in range(3):
        for dx in range(2, 6):
            cv.px(r[0] + dx, r[1] + dy, BONE_BASE if dy == 0 else BRONZE_BASE)

    # =========================================================================
    # ROW 4 (v=80..96): GLOWING AMBER-EMBER OIL FLASK (GLOW #8 -> 52 glowing px!)
    # =========================================================================
    r = reg("oil_flask_body", 0, 80, 10, 10)
    u0, v0 = r[0], r[1]
    for dy in range(10):
        for dx in range(10):
            is_border = dx in (0, 9) or dy in (0, 9)
            if dy <= 2:
                c = GLASS_DEEP if is_border else (GLASS_LIGHT if (dx == 2 and dy == 1) else GLASS_MID)
                cv.px(u0 + dx, v0 + dy, c)
            elif is_border:
                cv.px(u0 + dx, v0 + dy, lerp_rgb(GLASS_DEEP, EMBER_SCORCH, 0.35))
            else:
                cx = (dx - 4.5) / 3.8
                cy = (dy - 6.0) / 3.2
                dist = math.hypot(cx, cy)
                if dy == 3:
                    col = EMBER_CORE if dx in (4, 5) else EMBER_BRIGHT
                elif dist < 0.38:
                    col = EMBER_CORE
                elif dist < 0.74:
                    col = EMBER_BRIGHT
                else:
                    col = EMBER_BASE
                base_col = lerp_rgb(col, GLASS_LIGHT, 0.28) if (dx == 2 and 4 <= dy <= 7) else col
                cv.px(u0 + dx, v0 + dy, base_col)
                cv.gpx(u0 + dx, v0 + dy, col)

    r = reg("oil_flask_bottom", 12, 80, 6, 6)
    for dy in range(6):
        for dx in range(6):
            if dx in (0, 5) or dy in (0, 5):
                cv.px(r[0] + dx, r[1] + dy, lerp_rgb(GLASS_DEEP, EMBER_SCORCH, 0.4))
            else:
                col = EMBER_BRIGHT if (dx in (2, 3) and dy in (2, 3)) else EMBER_BASE
                cv.px(r[0] + dx, r[1] + dy, col)
                cv.gpx(r[0] + dx, r[1] + dy, (col[0], col[1], col[2], 235))

    r = reg("flask_glass", 20, 80, 6, 6)
    for dy in range(6):
        for dx in range(6):
            c = GLASS_DEEP if (dx in (0, 5) or dy in (0, 5)) else (GLASS_LIGHT if dx == 1 else GLASS_MID)
            cv.px(r[0] + dx, r[1] + dy, c)

    r = reg("flask_cork", 28, 80, 6, 6)
    for dy in range(6):
        for dx in range(6):
            cv.px(r[0] + dx, r[1] + dy, CORK_DARK if (dx in (0, 5) or dy == 5) else CORK_LIGHT)

    r = reg("steel_buckle", 36, 80, 10, 8)
    cv.fill_metal(*r, steel=True)
    for dy in range(2, 6):
        for dx in range(2, 8):
            cv.px(r[0] + dx, r[1] + dy, BOOT_AO)
    for dx in range(2, 6):
        cv.px(r[0] + dx, r[1] + 3, BONE_LIGHT)

    reg("transparent_px", 124, 124, 4, 4)

    return cv, uv


# ---------------------------------------------------------------------------
# Geometry Helpers (Per-Face UV, Mirror, Zero Z-Fighting)
# Rotation reference (verified against Blockbench, GeckoLib 4 & preview_geo.py):
#   +rx: -Z -> -Y, +Y -> -Z, -Y -> +Z, +Z -> +Y
#   +ry: +Z -> +X, -Z -> -X
#   +rz: +X -> -Y, -X -> +Y, +Y -> +X, -Y -> -X
# ---------------------------------------------------------------------------
def face_uv(region: UVRect) -> dict[str, list[int]]:
    u, v, w, h = region
    return {"uv": [u, v], "uv_size": [w, h]}


def make_cube(
    origin: Tuple[float, float, float],
    size: Tuple[float, float, float],
    uv_all: UVRect,
    *,
    north: UVRect | None = None,
    south: UVRect | None = None,
    east: UVRect | None = None,
    west: UVRect | None = None,
    up: UVRect | None = None,
    down: UVRect | None = None,
    pivot: Tuple[float, float, float] | None = None,
    rotation: Tuple[float, float, float] | None = None,
) -> dict[str, Any]:
    cube: dict[str, Any] = {
        "origin": [r4(origin[0]), r4(origin[1]), r4(origin[2])],
        "size": [r4(size[0]), r4(size[1]), r4(size[2])],
        "uv": {
            "north": face_uv(north or uv_all),
            "south": face_uv(south or uv_all),
            "east":  face_uv(east  or uv_all),
            "west":  face_uv(west  or uv_all),
            "up":    face_uv(up    or uv_all),
            "down":  face_uv(down  or uv_all),
        },
    }
    if pivot is not None:
        cube["pivot"] = [r4(pivot[0]), r4(pivot[1]), r4(pivot[2])]
    if rotation is not None:
        cube["rotation"] = [round(rotation[0], 3), round(rotation[1], 3), round(rotation[2], 3)]
    return cube


def mirror_x_cube(cube: dict[str, Any]) -> dict[str, Any]:
    ox, oy, oz = cube["origin"]
    sx, sy, sz = cube["size"]
    m: dict[str, Any] = {
        "origin": [r4(-(ox + sx)), oy, oz],
        "size": [sx, sy, sz],
        "uv": {
            "north": dict(cube["uv"]["north"]),
            "south": dict(cube["uv"]["south"]),
            "east":  dict(cube["uv"]["west"]),
            "west":  dict(cube["uv"]["east"]),
            "up":    dict(cube["uv"]["up"]),
            "down":  dict(cube["uv"]["down"]),
        },
    }
    if "pivot" in cube:
        px, py, pz = cube["pivot"]
        m["pivot"] = [r4(-px), py, pz]
    if "rotation" in cube:
        rx, ry, rz = cube["rotation"]
        m["rotation"] = [rx, round(-ry, 3), round(-rz, 3)]
    return m


# ---------------------------------------------------------------------------
# AAA Watertight Geometry Builder (~146–154 clean cubes, ZERO Z-fighting)
# ---------------------------------------------------------------------------
def build_geometry(uv: dict[str, UVRect]) -> dict[str, Any]:
    bones: list[dict[str, Any]] = []

    # =========================================================================
    # 1. armorHead — pivot [0, 24, 0]
    #    Watertight sculpted hunter hood (ZERO slits, >= 9.6 px free inside for
    #    hair!), smooth hugged rear taper toward the neck (ZERO blocky stairs!),
    #    contoured charcoal face mask, embroidered pine neck scarf, and 2
    #    natural gravity-draped scarf tails hanging down-back (~28 deg from
    #    vertical) offset to the right-rear (-X) so they never touch the quiver!
    # =========================================================================
    head: list[dict[str, Any]] = []

    # --- 1A. Watertight Inner Dark-Pine Hood Cavity Seal (strictly >= 9.64 px free inside!) ---
    # Inner top ceiling & side walls retreated 0.50px in -Z so profile is sleek and lets light reach the face
    head.append(make_cube(
        (-4.84, 32.82, -4.75), (9.68, 0.36, 9.58),
        uv["hood_lining"],
        up=uv["hood_cloth"],
        north=uv["hood_cowl_rim"],
        south=uv["hood_cloth"],
        east=uv["hood_cloth"],
        west=uv["hood_cloth"],
    ))
    # Flush inner side walls retreated 0.50px (-5.40 -> -4.90) while remaining sealed behind lapel_r
    inner_wall_r = make_cube(
        (-5.24, 24.40, -4.90), (0.42, 8.46, 9.80),
        uv["hood_cloth"],
        east=uv["hood_lining"],
        north=uv["hood_cowl_rim"],
    )
    head.append(inner_wall_r)
    head.append(mirror_x_cube(inner_wall_r))
    # Flush inner back wall (inner Z = +4.82 -> 9.64 px clear!)
    head.append(make_cube(
        (-4.84, 24.40, 4.82), (9.68, 8.46, 0.44),
        uv["hood_cloth"],
        north=uv["hood_lining"],
    ))

    # --- 1B. Sculpted Exterior Peaked Brow Visor & Sloped Crown Planes (embedded flush -> ZERO slits!) ---
    # Sharper peaked front brow chevron retreated 0.45px to match sleek lateral cowl edge
    head.append(make_cube(
        (-0.12, 33.86, -5.77), (5.54, 0.48, 2.20),
        uv["hood_cloth"],
        north=uv["hood_cowl_rim"],
        down=uv["hood_lining"],
        pivot=(0.0, 34.10, -4.45),
        rotation=(14.0, -3.5, 15.0),
    ))
    head.append(make_cube(
        (-5.42, 33.875, -5.77), (5.54, 0.48, 2.20),
        uv["hood_cloth"],
        north=uv["hood_cowl_rim"],
        down=uv["hood_lining"],
        pivot=(0.0, 34.115, -4.45),
        rotation=(14.0, 3.5, -15.0),
    ))
    # Front peak keystone & glowing ember brow rune crest
    head.append(make_cube(
        (-0.96, 33.92, -5.83), (1.92, 0.44, 2.05),
        uv["hood_cloth"],
        down=uv["hood_lining"],
        pivot=(0.0, 34.14, -4.45),
        rotation=(15.0, 0.0, 0.0),
    ))
    head.append(make_cube(
        (-0.54, 33.48, -5.89), (1.08, 0.72, 0.24),
        uv["hood_ember_crest"],
        pivot=(0.0, 33.84, -4.45),
        rotation=(15.0, 0.0, 0.0),
    ))

    # Sloped exterior hood crown (2 smooth angled roof tiers + center ridge seam)
    head.append(make_cube(
        (-0.10, 33.94, -4.25), (5.50, 0.48, 4.65),
        uv["hood_cloth"],
        down=uv["hood_lining"],
        pivot=(0.0, 34.18, -4.25),
        rotation=(-5.5, 0.0, 14.0),
    ))
    head.append(make_cube(
        (-5.40, 33.955, -4.25), (5.50, 0.48, 4.65),
        uv["hood_cloth"],
        down=uv["hood_lining"],
        pivot=(0.0, 34.195, -4.25),
        rotation=(-5.5, 0.0, -14.0),
    ))
    head.append(make_cube(
        (-0.10, 33.48, 0.10), (5.24, 0.48, 5.10),
        uv["hood_cloth"],
        down=uv["hood_lining"],
        pivot=(0.0, 33.72, 0.10),
        rotation=(-16.0, 0.0, 15.0),
    ))
    head.append(make_cube(
        (-5.14, 33.495, 0.10), (5.24, 0.48, 5.10),
        uv["hood_cloth"],
        down=uv["hood_lining"],
        pivot=(0.0, 33.735, 0.10),
        rotation=(-16.0, 0.0, -15.0),
    ))
    head.append(make_cube(
        (-0.84, 33.96, -4.20), (1.68, 0.40, 9.25),
        uv["hood_cloth"],
        pivot=(0.0, 34.16, -4.20),
        rotation=(-11.0, 0.0, 0.0),
    ))

    # Sculpted exterior beveled cheek lapels retreated 0.50px (-5.80 -> -5.30) to open face & light!
    lapel_r = make_cube(
        (-5.42, 24.45, -5.30), (0.68, 8.28, 1.20),
        uv["hood_cowl_rim"],
        east=uv["hood_lining"],
        pivot=(-5.10, 24.50, -4.70),
        rotation=(-2.5, -10.0, 3.0),
    )
    head.append(lapel_r)
    head.append(mirror_x_cube(lapel_r))

    # --- 1C. Smooth Sculpted Rear Hood Drape & Tapered Nape Point (zero sawtooth notches!) ---
    # Upper continuous rear hood slope curving smoothly from Tier 2 crown down the back of the head
    head.append(make_cube(
        (-4.20, 27.60, 4.78), (8.40, 4.85, 1.35),
        uv["hood_cloth"],
        down=uv["hood_lining"],
        pivot=(0.0, 32.45, 5.15),
        rotation=(-13.5, 0.0, 0.0),
    ))
    # Mid-lower tapered cloth fold hugging seamlessly down into the nape collar
    head.append(make_cube(
        (-2.85, 25.00, 4.70), (5.70, 3.60, 1.15),
        uv["hood_cloth"],
        down=uv["hood_lining"],
        pivot=(0.0, 28.55, 5.20),
        rotation=(-18.0, 0.0, 0.0),
    ))
    # Subtle slender hood tip resting cleanly over the rear neck scarf
    head.append(make_cube(
        (-1.40, 23.60, 4.68), (2.80, 2.35, 0.90),
        uv["hood_cloth"],
        down=uv["hood_lining"],
        pivot=(0.0, 25.90, 5.12),
        rotation=(-12.0, 0.0, 0.0),
    ))

    # --- 1D. Low Contoured Charcoal Mouth/Chin Mask (#181B1F) — ONLY Y=24.05..26.10 (head Y=0.05..2.10)! ---
    # Leaves the entire eye band (head Y=2.2..6.5) 100% open & unobstructed in-game!
    head.append(make_cube(
        (-4.24, 24.05, -4.58), (8.48, 2.05, 0.42),
        uv["face_mask"],
        pivot=(0.0, 25.08, -4.37),
        rotation=(-4.0, 0.0, 0.0),
    ))
    head.append(make_cube(
        (-2.40, 25.25, -4.70), (4.80, 0.78, 0.30),
        uv["face_mask"],
        pivot=(0.0, 25.64, -4.55),
        rotation=(-6.0, 0.0, 0.0),
    ))
    mask_side_r = make_cube(
        (-4.58, 24.05, -4.40), (0.40, 2.00, 4.95),
        uv["face_mask"],
    )
    head.append(mask_side_r)
    head.append(mirror_x_cube(mask_side_r))

    # --- 1E. Embroidered Forest-Pine Neck Scarf Collar ---
    head.append(make_cube(
        (-4.72, 23.15, -4.96), (9.44, 1.85, 1.15),
        uv["neck_scarf"],
        pivot=(0.0, 24.08, -4.38),
        rotation=(-12.0, 0.0, 0.0),
    ))
    head.append(make_cube(
        (-3.65, 22.35, -4.65), (7.30, 1.20, 0.90),
        uv["neck_scarf"],
        pivot=(0.0, 23.35, -4.20),
        rotation=(-18.0, 0.0, 0.0),
    ))
    scarf_side_r = make_cube(
        (-5.10, 23.15, -4.20), (0.88, 1.78, 8.65),
        uv["neck_scarf"],
    )
    head.append(scarf_side_r)
    head.append(mirror_x_cube(scarf_side_r))
    head.append(make_cube(
        (-4.40, 23.20, 4.18), (8.80, 1.72, 0.92),
        uv["neck_scarf"],
    ))

    # --- 1F. Two Chained Down-Back Scarf Tails (~24-31 deg from vertical, offset RIGHT-REAR -X!) ---
    # Exact trigonometric endpoint chaining with 0.18px overlap at each joint -> ZERO floating gaps!
    # Tail 1 (outer right-rear, x_top = -2.65)
    head.append(make_cube(
        (-3.34, 20.70, 4.31), (1.38, 3.00, 0.28),
        uv["scarf_tail_base"],
        pivot=(-2.65, 23.70, 4.45),
        rotation=(24.0, 0.0, 5.0),
    ))
    head.append(make_cube(
        (-3.52, 18.28, 5.47), (1.28, 2.85, 0.26),
        uv["scarf_tail_base"],
        pivot=(-2.88, 21.13, 5.60),
        rotation=(31.0, 0.0, 6.0),
    ))
    head.append(make_cube(
        (-3.71, 16.30, 6.86), (1.18, 2.55, 0.24),
        uv["transparent_px"],
        north=uv["scarf_tail_tip"],
        south=uv["scarf_tail_tip"],
        east=uv["scarf_tail_tip"],
        west=uv["scarf_tail_tip"],
        pivot=(-3.12, 18.85, 6.98),
        rotation=(20.0, 0.0, 4.0),
    ))

    # Tail 2 (inner right-rear companion, x_top = -1.15, shorter drape completely clear of quiver!)
    head.append(make_cube(
        (-1.78, 21.05, 4.34), (1.26, 2.65, 0.28),
        uv["scarf_tail_base"],
        pivot=(-1.15, 23.70, 4.48),
        rotation=(20.0, 0.0, 2.0),
    ))
    head.append(make_cube(
        (-1.81, 18.87, 5.20), (1.16, 2.50, 0.26),
        uv["scarf_tail_base"],
        pivot=(-1.23, 21.37, 5.33),
        rotation=(27.0, 0.0, 3.0),
    ))
    head.append(make_cube(
        (-1.88, 17.05, 6.27), (1.08, 2.25, 0.24),
        uv["transparent_px"],
        north=uv["scarf_tail_tip"],
        south=uv["scarf_tail_tip"],
        east=uv["scarf_tail_tip"],
        west=uv["scarf_tail_tip"],
        pivot=(-1.34, 19.30, 6.39),
        rotation=(17.0, 0.0, 2.0),
    ))

    bones.append({
        "name": "armorHead",
        "pivot": [0, 24, 0],
        "cubes": head,
    })

    # =========================================================================
    # 2. armorBody — pivot [0, 24, 0]
    #    - Clean mahogany jerkin with crossed baldric straps (NO upper orange
    #      square patches, NO flanking white sticks under brooch!).
    #    - 2-layer 3D sculpted diamond chest brooch: burnished bronze bezel +
    #      proud glowing magma-ember gem (impossible to render black!).
    #    - ZERO rear brown pouches or straps sticking through/under the cape!
    #    - Diagonal 3D quiver seated 100% OUTSIDE (+Z) on top of the cape!
    # =========================================================================
    body: list[dict[str, Any]] = []

    # --- 2A. Base Charcoal Under-Tunic & Tailored Mahogany Jerkin ---
    body.append(make_cube(
        (-4.24, 12.10, -2.24), (8.48, 11.95, 4.48),
        uv["under_tunic"],
        north=uv["chest_leather"],
        south=uv["chest_leather"],
    ))
    pec_r = make_cube(
        (-3.95, 17.55, -2.54), (3.78, 5.20, 0.38),
        uv["chest_pec"],
        pivot=(-2.06, 20.15, -2.35),
        rotation=(0.0, 5.5, 0.0),
    )
    body.append(pec_r)
    body.append(mirror_x_cube(pec_r))

    body.append(make_cube(
        (-3.55, 13.30, -2.46), (7.10, 4.45, 0.32),
        uv["chest_leather"],
    ))
    body.append(make_cube(
        (-3.82, 13.40, 2.14), (7.64, 9.65, 0.28),
        uv["chest_leather"],
    ))

    # --- 2B. Clean Crossed Front Baldric Straps + Two Sleek Bronze Buckles ---
    body.append(make_cube(
        (-0.54, 13.15, -2.72), (1.08, 11.00, 0.26),
        uv["leather_strap"],
        pivot=(0.0, 18.65, -2.59),
        rotation=(0.0, 0.0, -34.0),
    ))
    body.append(make_cube(
        (-0.48, 13.35, -2.66), (0.96, 10.50, 0.22),
        uv["leather_strap"],
        pivot=(0.0, 18.60, -2.55),
        rotation=(0.0, 0.0, 34.0),
    ))
    # Shoulder strap bridges linking neatly over the collarbones
    body.append(make_cube(
        (2.45, 23.62, -2.42), (1.10, 0.42, 4.78),
        uv["leather_strap"],
    ))
    body.append(make_cube(
        (-3.55, 23.62, -2.42), (1.02, 0.42, 4.78),
        uv["leather_strap"],
    ))
    # Two burnished bronze buckles aligned flush on the upper crossed chest straps
    body.append(make_cube(
        (1.50, 20.68, -2.86), (1.18, 0.86, 0.24),
        uv["bronze_hardware"],
        pivot=(2.09, 21.11, -2.74),
        rotation=(0.0, 0.0, -34.0),
    ))
    body.append(make_cube(
        (-2.62, 20.58, -2.80), (1.12, 0.82, 0.22),
        uv["bronze_hardware"],
        pivot=(-2.06, 20.99, -2.69),
        rotation=(0.0, 0.0, 34.0),
    ))

    # --- 2C. Hero 2-Layer 3D Runic Ember Chest Brooch (Prominent Bronze Frame + Glowing Ember Gem!) ---
    # Layer 1: Prominent burnished bronze diamond bezel
    body.append(make_cube(
        (-1.17, 17.61, -2.96), (2.34, 2.34, 0.30),
        uv["bronze_bezel"],
        pivot=(0.0, 18.78, -2.81),
        rotation=(0.0, 0.0, 45.0),
    ))
    # Layer 2: Proud glowing magma-orange diamond ember gem seated cleanly in front!
    body.append(make_cube(
        (-0.72, 18.06, -3.10), (1.44, 1.44, 0.20),
        uv["chest_ember_gem"],
        pivot=(0.0, 18.78, -3.00),
        rotation=(0.0, 0.0, 45.0),
    ))

    # --- 2D. Hunter Belt, Steel Buckle, Front Pouches & Tilted Glowing Oil Flask ---
    body.append(make_cube(
        (-4.52, 11.95, -2.54), (9.04, 1.62, 5.08),
        uv["field_belt"],
    ))
    body.append(make_cube(
        (-0.96, 11.82, -2.84), (1.92, 1.86, 0.36),
        uv["steel_buckle"],
    ))
    body.append(make_cube(
        (1.65, 11.35, -2.96), (1.72, 2.05, 0.62),
        uv["belt_pouch"],
        pivot=(2.51, 13.20, -2.65),
        rotation=(-6.0, -8.0, 0.0),
    ))
    body.append(make_cube(
        (-3.20, 11.45, -2.94), (1.58, 1.92, 0.58),
        uv["belt_pouch"],
        pivot=(-2.41, 13.20, -2.65),
        rotation=(-6.0, 8.0, 0.0),
    ))

    # Tilted Glowing Incendiary Amber-Ember Oil Flask hanging naturally on Right Hip (-X)
    f_piv = (-4.55, 12.15, -1.15)
    f_rot = (-6.0, 10.0, 14.0)
    body.append(make_cube(
        (-4.74, 11.65, -1.34), (0.38, 0.85, 0.38),
        uv["strap_band"],
        pivot=f_piv, rotation=f_rot,
    ))
    body.append(make_cube(
        (-4.84, 11.48, -1.44), (0.58, 0.42, 0.58),
        uv["flask_cork"],
        pivot=f_piv, rotation=f_rot,
    ))
    body.append(make_cube(
        (-4.92, 10.92, -1.52), (0.74, 0.60, 0.74),
        uv["flask_glass"],
        pivot=f_piv, rotation=f_rot,
    ))
    body.append(make_cube(
        (-5.26, 9.48, -1.86), (1.42, 1.48, 1.42),
        uv["oil_flask_body"],
        up=uv["flask_glass"],
        down=uv["oil_flask_bottom"],
        pivot=f_piv, rotation=f_rot,
    ))

    # --- 2E. Open-Front Ranger Coat-Tail Skirt (pure deep-pine cloth, leaves trousers & knees clear!) ---
    coat_side_r = make_cube(
        (-4.58, 6.85, -2.05), (0.34, 5.35, 4.20),
        uv["cape_cloth"],
        down=uv["transparent_px"],
        pivot=(-4.41, 12.10, 0.0),
        rotation=(0.0, 0.0, 10.0),
    )
    body.append(coat_side_r)
    body.append(mirror_x_cube(coat_side_r))

    coat_front_r = make_cube(
        (-4.50, 7.60, -2.56), (1.72, 4.60, 0.32),
        uv["cape_cloth"],
        pivot=(-3.64, 12.10, -2.40),
        rotation=(-8.0, 12.0, 8.5),
    )
    body.append(coat_front_r)
    body.append(mirror_x_cube(coat_front_r))

    # Rear flared coat-tail tucked neatly INSIDE the cape (no interference)
    body.append(make_cube(
        (-4.00, 6.50, 2.24), (8.00, 5.70, 0.30),
        uv["coat_tail_hem"],
        down=uv["transparent_px"],
        pivot=(0.0, 12.10, 2.39),
        rotation=(7.0, 0.0, 0.0),
    ))

    # --- 2F. Hero Diagonal 3D Quiver — Shifted +Z to stay 100% OUTSIDE the 14.5-17.5 deg sloped cape & clear of armorHead! ---
    q_piv = (2.90, 19.10, 6.40)
    q_rot = (6.0, 4.0, 32.0)
    body.append(make_cube(
        (1.85, 14.10, 5.50), (2.10, 7.90, 1.85),
        uv["quiver_body"],
        pivot=q_piv, rotation=q_rot,
    ))
    body.append(make_cube(
        (1.68, 21.60, 5.33), (2.44, 1.05, 2.20),
        uv["quiver_rim"],
        pivot=q_piv, rotation=q_rot,
    ))
    body.append(make_cube(
        (1.76, 18.85, 5.41), (2.28, 0.50, 2.04),
        uv["bronze_hardware"],
        pivot=q_piv, rotation=q_rot,
    ))
    body.append(make_cube(
        (1.78, 15.75, 5.43), (2.24, 0.50, 2.00),
        uv["bronze_hardware"],
        pivot=q_piv, rotation=q_rot,
    ))
    # Leather quiver-harness pad bridging quiver cleanly onto sloped cape surface
    body.append(make_cube(
        (2.20, 16.40, 4.20), (1.40, 4.60, 1.40),
        uv["leather_strap"],
        pivot=q_piv, rotation=q_rot,
    ))

    bones.append({
        "name": "armorBody",
        "pivot": [0, 24, 0],
        "cubes": body,
    })

    # =========================================================================
    # 2b. quiver_embers — parent: armorBody
    #     5 stylized hunter arrows shortened 1.2px & angled +6 deg outward so
    #     zero feathers ever clip armorHead even during full head rotation!
    # =========================================================================
    arrow_specs = [
        (-0.62, 0.35, -0.26, -3.5, -8.5),
        (-0.22, 1.00, -0.14, -1.5, -3.5),
        ( 0.14, 1.45,  0.04,  0.5,  1.0),
        ( 0.48, 1.02,  0.20,  2.0,  5.5),
        ( 0.74, 0.40, -0.06, -1.5,  9.5),
    ]
    quiver_arrows: list[dict[str, Any]] = []
    for adx, ady, adz, srx, srz in arrow_specs:
        ax = q_piv[0] + adx
        ay_base = 21.65 + ady
        az = q_piv[2] + adz
        arot = (q_rot[0] + srx, q_rot[1], q_rot[2] + srz)
        quiver_arrows.append(make_cube(
            (ax - 0.13, ay_base, az - 0.13), (0.26, 3.90, 0.26),
            uv["arrow_shaft"],
            pivot=q_piv, rotation=arot,
        ))
        quiver_arrows.append(make_cube(
            (ax - 0.74, ay_base + 1.95, az - 0.03), (1.48, 2.35, 0.06),
            uv["transparent_px"],
            north=uv["arrow_ivory_fletch"],
            south=uv["arrow_ivory_fletch"],
            pivot=q_piv, rotation=arot,
        ))
        quiver_arrows.append(make_cube(
            (ax - 0.03, ay_base + 1.95, az - 0.74), (0.06, 2.35, 1.48),
            uv["transparent_px"],
            east=uv["arrow_ivory_fletch"],
            west=uv["arrow_ivory_fletch"],
            pivot=q_piv, rotation=arot,
        ))

    bones.append({
        "name": "quiver_embers",
        "parent": "armorBody",
        "pivot": list(q_piv),
        "cubes": quiver_arrows,
    })

    # =========================================================================
    # 2c. Clean Flowing Asymmetric Half-Cape — 3 LONG, THIN (0.30 px) PANELS!
    #     ZERO stacked roof-shingle cuts, ZERO thick blocks!
    #     - ranger_cape_upper: sleek draped left-shoulder mantle + bronze clasp.
    #     - ranger_cape_lower: 3 long continuous 0.30 px panels staggered in Z
    #       by exactly 0.10 px (z = 2.48 / 2.58 / 2.68), sweeping smoothly from
    #       y=22.4 down to y=5.0..6.2 with non-repeating ash-and-ember hems!
    # =========================================================================
    cape_upper: list[dict[str, Any]] = [
        # Sleek sculpted left-shoulder mantle drape
        make_cube(
            (1.65, 22.95, -2.52), (4.60, 1.15, 5.10),
            uv["cape_cloth"],
            pivot=(3.95, 23.55, 0.0),
            rotation=(2.0, -3.0, 9.5),
        ),
        make_cube(
            (4.15, 21.15, -2.58), (4.25, 2.10, 5.16),
            uv["cape_cloth"],
            pivot=(6.25, 23.20, 0.0),
            rotation=(2.5, -2.0, 11.5),
        ),
        # Burnished bronze shoulder clasp at left collarbone
        make_cube(
            (2.85, 22.35, -2.84), (1.10, 0.90, 0.32),
            uv["bronze_hardware"],
            pivot=(3.40, 22.80, -2.68),
            rotation=(0.0, -8.0, 10.0),
        ),
    ]
    bones.append({
        "name": "ranger_cape_upper",
        "parent": "armorBody",
        "pivot": [1.6, 22.4, 2.62],
        "cubes": cape_upper,
    })

    cape_lower: list[dict[str, Any]] = [
        # Tucked strictly inside x <= 4.15 & pitched 14.5-17.5 deg back (+Z) so armorLeftArm swings 100% free!
        # Panel 1 (Right-back diagonal sweep, 0.30 px thin, z = 2.52)
        make_cube(
            (-3.10, 6.40, 2.52), (2.85, 16.25, 0.30),
            uv["cape_panel_1"],
            down=uv["transparent_px"],
            pivot=(-1.68, 22.65, 2.67),
            rotation=(14.5, -5.0, -1.5),
        ),
        # Panel 2 (Center-back main long sweep, 0.30 px thin, z = 2.62 -> +0.10 px stagger!)
        make_cube(
            (-0.65, 5.20, 2.62), (2.90, 17.45, 0.30),
            uv["cape_panel_2"],
            down=uv["transparent_px"],
            pivot=(0.80, 22.65, 2.77),
            rotation=(16.0, -1.0, -2.5),
        ),
        # Panel 3 (Left-back panel tucked cleanly inside x <= 4.15 so left arm never clips while walking!)
        make_cube(
            (1.85, 5.80, 2.72), (2.30, 16.85, 0.30),
            uv["cape_panel_3"],
            down=uv["transparent_px"],
            pivot=(3.00, 22.65, 2.87),
            rotation=(17.5, 4.0, -3.5),
        ),
    ]
    bones.append({
        "name": "ranger_cape_lower",
        "parent": "ranger_cape_upper",
        "pivot": [1.6, 22.65, 2.62],
        "cubes": cape_lower,
    })

    # =========================================================================
    # 3. armorRightArm ([-5, 22, 0]) & armorLeftArm ([5, 22, 0])
    #    - 100% solid opaque charcoal/pine upper sleeve on BOTH arms (ZERO
    #      bicep holes!).
    #    - Right shoulder laminated 3-plate leather pauldron hugged TIGHT to
    #      the arm (ZERO empty gap behind plates, NO protruding white fang!).
    #    - Tight, gap-free leather archer bracers hugging softened ivory wraps!
    # =========================================================================
    right_arm: list[dict[str, Any]] = [
        # Full opaque charcoal-pine upper sleeve (completely closes bicep & top shoulder!)
        make_cube(
            (-8.22, 17.50, -2.24), (4.44, 6.65, 4.48),
            uv["arm_sleeve_solid"],
        ),
        # --- 3A. Complete Flush Laminated 3-Plate Hunter Pauldron + Aged-Ivory Shoulder Fang ---
        # Top inner shoulder seal cap closing any gap between sleeve & outer pauldron arch
        make_cube(
            (-8.36, 23.58, -2.38), (4.54, 0.62, 4.76),
            uv["pauldron_p1"],
        ),
        # Sloped outer shoulder arch cap hugging the upper shoulder cleanly
        make_cube(
            (-8.58, 23.76, -2.48), (4.16, 0.54, 4.96),
            uv["pauldron_p1"],
            pivot=(-6.50, 24.02, 0.0),
            rotation=(0.0, 0.0, -9.0),
        ),
        # Plate 1 (Upper mahogany lame + front/back beveled wrap wings hugged flush to sleeve!)
        make_cube(
            (-8.48, 21.85, -1.52), (0.48, 2.25, 3.04),
            uv["pauldron_p1"],
            pivot=(-8.22, 23.95, 0.0),
            rotation=(0.0, 0.0, 8.0),
        ),
        make_cube(
            (-8.46, 21.83, -2.44), (0.46, 2.20, 1.06),
            uv["pauldron_p1"],
            pivot=(-8.22, 22.92, -1.44),
            rotation=(0.0, -10.0, 8.0),
        ),
        make_cube(
            (-8.46, 21.83, 1.38), (0.46, 2.20, 1.06),
            uv["pauldron_p1"],
            pivot=(-8.22, 22.92, 1.44),
            rotation=(0.0, 10.0, 8.0),
        ),
        # Plate 2 (Mid mahogany lame + beveled wrap wings, zero gap!)
        make_cube(
            (-8.54, 19.95, -1.46), (0.48, 2.15, 2.92),
            uv["pauldron_p2"],
            pivot=(-8.28, 21.98, 0.0),
            rotation=(0.0, 0.0, 5.0),
        ),
        make_cube(
            (-8.52, 19.93, -2.36), (0.46, 2.10, 1.02),
            uv["pauldron_p2"],
            pivot=(-8.28, 20.98, -1.38),
            rotation=(0.0, -10.0, 5.0),
        ),
        make_cube(
            (-8.52, 19.93, 1.34), (0.46, 2.10, 1.02),
            uv["pauldron_p2"],
            pivot=(-8.28, 20.98, 1.38),
            rotation=(0.0, 10.0, 5.0),
        ),
        # Plate 3 (Lower dark-mahogany lame seated flush onto sleeve!)
        make_cube(
            (-8.58, 18.25, -2.28), (0.46, 1.95, 4.56),
            uv["pauldron_p3"],
            pivot=(-8.34, 20.05, 0.0),
            rotation=(0.0, 0.0, 2.5),
        ),
        # Small Aged-Ivory Hunter Fang (#DDD0B8) tilted smoothly along the shoulder slope!
        # Rooted flush into the shoulder arch & angled gently outward-downward along the pauldron line
        make_cube(
            (-8.82, 23.62, -0.58), (0.95, 0.48, 0.50),
            uv["ivory_fang"],
            pivot=(-8.34, 23.86, -0.33),
            rotation=(0.0, -12.0, -24.0),
        ),
        make_cube(
            (-9.42, 23.92, -0.72), (0.72, 0.34, 0.36),
            uv["ivory_fang"],
            pivot=(-9.06, 24.09, -0.54),
            rotation=(0.0, -18.0, -38.0),
        ),
        # Securing leather arm strap
        make_cube(
            (-8.32, 19.80, -2.34), (4.62, 0.40, 4.68),
            uv["strap_band"],
        ),
        # --- 3B. Softened Ivory Forearm Wraps + Tight Gap-Free Leather Bracer ---
        make_cube(
            (-8.18, 13.75, -2.18), (4.36, 3.85, 4.36),
            uv["ivory_wraps"],
        ),
        # Tight 360-degree sculpted leather bracer cuff hugging the ivory wraps cleanly
        # (leaves a crisp band of #DDD0B8 ivory wraps visible above & below with zero gaps!)
        make_cube(
            (-8.38, 14.42, -2.32), (4.64, 2.15, 4.64),
            uv["bracer_guard"],
        ),
        # Outer reinforced leather guard plate flush on bracer (-X)
        make_cube(
            (-8.54, 14.52, -1.78), (0.28, 1.95, 3.56),
            uv["bracer_guard"],
        ),
        # Two tight leather securing straps
        make_cube(
            (-8.44, 16.25, -2.38), (4.76, 0.34, 4.76),
            uv["strap_band"],
        ),
        make_cube(
            (-8.44, 14.48, -2.38), (4.76, 0.34, 4.76),
            uv["strap_band"],
        ),
        # Fingerless archer glove cuff
        make_cube(
            (-8.28, 13.28, -2.28), (4.52, 0.72, 4.56),
            uv["archer_glove"],
        ),
    ]

    # Left Arm (+X, bow-holding arm — full opaque sleeve + tight gap-free glowing ember bracer!)
    left_arm: list[dict[str, Any]] = [
        # Full opaque charcoal-pine upper sleeve (bicep completely enclosed!)
        make_cube(
            (3.78, 17.50, -2.24), (4.44, 6.55, 4.48),
            uv["arm_sleeve_solid"],
        ),
        # Draped pine shoulder mantle cap hugging upper left sleeve seamlessly
        make_cube(
            (3.68, 21.15, -2.40), (4.68, 3.00, 4.80),
            uv["cape_cloth"],
        ),
        # Softened aged-ivory forearm linen wraps (#DDD0B8)
        make_cube(
            (3.82, 13.75, -2.18), (4.36, 3.85, 4.36),
            uv["ivory_wraps"],
        ),
        # Tight 360-degree mahogany bow-arm bracer hugging the ivory wraps (ZERO corner gaps!)
        make_cube(
            (3.74, 14.38, -2.32), (4.64, 2.25, 4.64),
            uv["bracer_guard"],
        ),
        # Raised outer bow-guard plate with slender glowing ember filament (+X, flush on bracer!)
        make_cube(
            (8.26, 14.45, -1.62), (0.30, 2.10, 3.24),
            uv["bracer_ember_guard"],
        ),
        # Two tight leather securing straps
        make_cube(
            (3.68, 16.32, -2.38), (4.76, 0.34, 4.76),
            uv["strap_band"],
        ),
        make_cube(
            (3.68, 14.44, -2.38), (4.76, 0.34, 4.76),
            uv["strap_band"],
        ),
        # Fingerless archer glove cuff
        make_cube(
            (3.76, 13.28, -2.28), (4.52, 0.72, 4.56),
            uv["archer_glove"],
        ),
    ]

    bones.append({
        "name": "armorRightArm",
        "pivot": [-5, 22, 0],
        "cubes": right_arm,
    })
    bones.append({
        "name": "armorLeftArm",
        "pivot": [5, 22, 0],
        "cubes": left_arm,
    })

    # =========================================================================
    # 4. armorRightLeg ([-2, 12, 0]) & armorLeftLeg ([2, 12, 0])
    #    Strictly disjoint across X=0 (|x| >= 0.06).
    #    ZERO brown pouches on armorLeftLeg so nothing protrudes under the cape!
    # =========================================================================
    def build_base_leg(side: int) -> list[dict[str, Any]]:
        leg: list[dict[str, Any]] = [
            make_cube(
                (-4.26, 4.65, -2.26), (4.20, 7.35, 4.52),
                uv["trousers_cloth"],
            ),
            make_cube(
                (-4.30, 4.95, -2.30), (4.24, 1.25, 4.60),
                uv["ivory_wraps"],
            ),
            make_cube(
                (-3.76, 6.20, -2.66), (3.20, 2.25, 0.44),
                uv["knee_pad"],
                pivot=(-2.16, 7.32, -2.44),
                rotation=(-5.0, 0.0, 0.0),
            ),
            make_cube(
                (-4.32, 6.90, -2.32), (4.26, 0.44, 4.64),
                uv["strap_band"],
            ),
            make_cube(
                (-4.34, 9.65, -2.34), (4.28, 0.48, 4.68),
                uv["strap_band"],
            ),
        ]
        if side > 0:
            leg = [mirror_x_cube(c) for c in leg]
        return leg

    right_leg = build_base_leg(-1)
    # Right outer thigh (away from cape): compact hunter throwing-knife sheath
    right_leg.append(make_cube(
        (-4.68, 7.60, -0.74), (0.40, 2.65, 0.98),
        uv["knife_sheath"],
        pivot=(-4.48, 9.55, -0.25),
        rotation=(8.0, 0.0, 2.0),
    ))
    right_leg.append(make_cube(
        (-4.66, 10.20, -0.64), (0.36, 0.95, 0.68),
        uv["ivory_fang"],
        pivot=(-4.48, 9.55, -0.25),
        rotation=(8.0, 0.0, 2.0),
    ))

    # Left leg kept clean & sleek so ZERO leather protrudes beneath the green half-cape!
    left_leg = build_base_leg(+1)

    bones.append({
        "name": "armorRightLeg",
        "pivot": [-2, 12, 0],
        "cubes": right_leg,
    })
    bones.append({
        "name": "armorLeftLeg",
        "pivot": [2, 12, 0],
        "cubes": left_leg,
    })

    # =========================================================================
    # 5. armorRightBoot ([-2, 12, 0]) & armorLeftBoot ([2, 12, 0])
    # =========================================================================
    def build_boot(side: int) -> list[dict[str, Any]]:
        boot: list[dict[str, Any]] = [
            make_cube(
                (-4.32, 0.64, -2.34), (4.26, 4.42, 4.68),
                uv["boot_shaft"],
            ),
            make_cube(
                (-4.48, 4.22, -2.50), (4.42, 1.04, 5.00),
                uv["boot_cuff"],
            ),
            make_cube(
                (-4.42, 0.00, -2.86), (4.36, 0.66, 5.34),
                uv["boot_sole"],
            ),
            make_cube(
                (-4.24, 0.64, -2.82), (4.06, 1.12, 0.72),
                uv["boot_toe"],
            ),
            make_cube(
                (-3.88, 1.56, -2.62), (3.34, 0.48, 0.60),
                uv["boot_toe"],
                pivot=(-2.21, 1.80, -2.32),
                rotation=(15.0, 0.0, 0.0),
            ),
            make_cube(
                (-4.38, 1.42, -2.40), (4.32, 0.36, 4.80),
                uv["strap_band"],
            ),
            make_cube(
                (-4.38, 2.86, -2.39), (4.32, 0.36, 4.78),
                uv["strap_band"],
            ),
            make_cube(
                (-4.56, 1.28, -0.68), (0.24, 0.64, 0.84),
                uv["bronze_hardware"],
            ),
            make_cube(
                (-2.54, 2.28, -2.52), (0.68, 1.72, 0.22),
                uv["boot_ember_trim"],
            ),
            make_cube(
                (-2.50, 1.08, 2.28), (0.62, 1.32, 0.22),
                uv["boot_ember_trim"],
            ),
        ]
        if side > 0:
            boot = [mirror_x_cube(c) for c in boot]
        return boot

    bones.append({
        "name": "armorRightBoot",
        "pivot": [-2, 12, 0],
        "cubes": build_boot(-1),
    })
    bones.append({
        "name": "armorLeftBoot",
        "pivot": [2, 12, 0],
        "cubes": build_boot(+1),
    })

    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.ember_ranger_armor",
                    "texture_width": TEX_W,
                    "texture_height": TEX_H,
                    "visible_bounds_width": 3.5,
                    "visible_bounds_height": 3.8,
                    "visible_bounds_offset": [0, 1.30, 0],
                },
                "bones": bones,
            }
        ],
    }


def validate_bedrock_export(geo: dict[str, Any], base_img: Image.Image) -> None:
    """
    Strict Bedrock 1.12.0 / Blockbench / GeckoLib 4 export validator:
      1. Every cube uses explicit 6-face Per-Face UV with integer uv_size >= 1 inside [0, 128].
      2. Every cube with 'rotation' explicitly declares 'pivot'.
      3. No solid cube face accidentally samples transparent (alpha == 0) atlas pixels
         (only explicitly allowed ragged-hem / feather / scarf-tip / thin-edge regions may).
    """
    allowed_alpha_uvs = {
        (102, 0, 8, 10),    # scarf_tail_tip (swallowtail notch)
        (16, 18, 10, 34),   # cape_panel_1 (ragged hem)
        (26, 18, 10, 34),   # cape_panel_2 (ragged hem)
        (36, 18, 10, 34),   # cape_panel_3 (ragged hem)
        (20, 34, 18, 18),   # coat_tail_hem (ragged hem)
        (34, 56, 10, 14),   # arrow_ivory_fletch (feathered vane)
        (124, 124, 4, 4),   # transparent_px (thin 2D edge)
    }
    px = base_img.load()
    faces = ("north", "south", "east", "west", "up", "down")
    for bone in geo["minecraft:geometry"][0]["bones"]:
        bname = bone["name"]
        for idx, cube in enumerate(bone.get("cubes", [])):
            if "rotation" in cube and "pivot" not in cube:
                raise AssertionError(f"{bname}[{idx}] has rotation without explicit pivot")
            uv_map = cube.get("uv")
            if not isinstance(uv_map, dict):
                raise AssertionError(f"{bname}[{idx}] must use Per-Face UV dict, not Box UV")
            for f in faces:
                if f not in uv_map:
                    raise AssertionError(f"{bname}[{idx}] missing face UV '{f}'")
                u, v = uv_map[f]["uv"]
                uw, vh = uv_map[f]["uv_size"]
                if not all(isinstance(n, int) for n in (u, v, uw, vh)):
                    raise AssertionError(f"{bname}[{idx}].{f} UV must be integers: {(u, v, uw, vh)}")
                if uw < 1 or vh < 1 or u < 0 or v < 0 or u + uw > TEX_W or v + vh > TEX_H:
                    raise AssertionError(f"{bname}[{idx}].{f} UV OOB: {(u, v, uw, vh)}")
                if (u, v, uw, vh) not in allowed_alpha_uvs:
                    for py in range(v, v + vh):
                        for px_x in range(u, u + uw):
                            if px[px_x, py][3] == 0:
                                raise AssertionError(
                                    f"{bname}[{idx}].{f} samples transparent pixel ({px_x},{py}) in {(u, v, uw, vh)}"
                                )


def main() -> None:
    GEO_OUT.parent.mkdir(parents=True, exist_ok=True)
    TEX_OUT.parent.mkdir(parents=True, exist_ok=True)

    cv, uv = paint_atlas()
    geo = build_geometry(uv)
    validate_bedrock_export(geo, cv.base)

    cv.base.save(TEX_OUT)
    cv.glow.save(GLOW_OUT)
    GEO_OUT.write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")

    glow_data = list(
        cv.glow.get_flattened_data()
        if hasattr(cv.glow, "get_flattened_data")
        else cv.glow.getdata()
    )
    emissive_px = sum(1 for _, _, _, a in glow_data if a > 0)
    transparent_px = len(glow_data) - emissive_px

    bones = geo["minecraft:geometry"][0]["bones"]
    total_cubes = 0
    print("Ember Ranger Armor (Blockbench Polish) generated successfully:")
    for b in bones:
        n = len(b.get("cubes", []))
        total_cubes += n
        print(f"  - {b['name']}: {n} cubes (pivot={b['pivot']})")
    print(f"Total cubes: {total_cubes}")
    print(f"Texture: {TEX_OUT.relative_to(ROOT)} ({TEX_W}x{TEX_H})")
    print(f"Glowmask: {GLOW_OUT.relative_to(ROOT)} (emissive={emissive_px}px, transparent={transparent_px}px)")


if __name__ == "__main__":
    main()
