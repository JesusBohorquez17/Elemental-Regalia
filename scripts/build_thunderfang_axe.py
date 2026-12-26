#!/usr/bin/env python3
"""
AAA Procedural Generator for Thunderfang Axe (Storm Jarl Set - Elemental Regalia).

Generates from scratch:
  - src/main/resources/assets/elemental_regalia/geo/item/thunderfang_axe.geo.json
  - src/main/resources/assets/elemental_regalia/textures/item/thunderfang_axe.png (64x64)
  - src/main/resources/assets/elemental_regalia/textures/item/thunderfang_axe_glowmask.png (64x64)

Coordinate convention (matches held-item orientation in thunderfang_axe.geo.json):
  - Y axis: shaft vertical axis (~28.6px total, grip pivot at [0, 8, 0], head pivot at [0, 20, 0])
  - -Z axis: main bearded front blade
  - +Z axis: compact curved counter-blade
  - X axis: blade depth/thickness axis (strict non-overlapping thickness hierarchy -> ZERO Z-fighting)
"""

from __future__ import annotations

import json
import math
import random
from pathlib import Path
from typing import Dict, List, Tuple

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "elemental_regalia"
GEO_OUT = ASSETS / "geo" / "item" / "thunderfang_axe.geo.json"
TEX_OUT = ASSETS / "textures" / "item" / "thunderfang_axe.png"
GLOW_OUT = ASSETS / "textures" / "item" / "thunderfang_axe_glowmask.png"

TEX_W = 64
TEX_H = 64

RGBA = Tuple[int, int, int, int]


# ---------------------------------------------------------------------------
# Color & Pixel Helpers
# ---------------------------------------------------------------------------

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


def shade(c: RGBA, delta: float) -> RGBA:
    return (
        clamp(c[0] + delta),
        clamp(c[1] + delta),
        clamp(c[2] + delta),
        c[3],
    )


def blend_over(dst: RGBA, src: RGBA) -> RGBA:
    sa = src[3] / 255.0
    da = dst[3] / 255.0
    out_a = sa + da * (1.0 - sa)
    if out_a <= 1e-6:
        return (0, 0, 0, 0)
    r = (src[0] * sa + dst[0] * da * (1.0 - sa)) / out_a
    g = (src[1] * sa + dst[1] * da * (1.0 - sa)) / out_a
    b = (src[2] * sa + dst[2] * da * (1.0 - sa)) / out_a
    return (clamp(r), clamp(g), clamp(b), clamp(out_a * 255))


def set_px(img: Image.Image, x: int, y: int, col: RGBA) -> None:
    if 0 <= x < TEX_W and 0 <= y < TEX_H:
        img.putpixel((x, y), col)


def blend_px(img: Image.Image, x: int, y: int, col: RGBA) -> None:
    if 0 <= x < TEX_W and 0 <= y < TEX_H:
        cur = img.getpixel((x, y))
        img.putpixel((x, y), blend_over(cur, col))


# Palette
IRON_DEEP = hex_rgba("#1E2329")
IRON_DARK = hex_rgba("#2B323B")
IRON_MID = hex_rgba("#3D4652")
IRON_LIGHT = hex_rgba("#586372")
IRON_HILITE = hex_rgba("#7D8A9C")

STEEL_DARK = hex_rgba("#5A6573")
STEEL_MID = hex_rgba("#8D9AA8")
STEEL_LIGHT = hex_rgba("#BCC7D4")
STEEL_BRIGHT = hex_rgba("#E4ECF4")
STEEL_GLINT = hex_rgba("#F7FAFC")

BRONZE_DEEP = hex_rgba("#4A341C")
BRONZE_DARK = hex_rgba("#6E4E29")
BRONZE_MID = hex_rgba("#9B7038")
BRONZE_LIGHT = hex_rgba("#C89B54")
BRONZE_HILITE = hex_rgba("#E3BD76")

WOOD_DEEP = hex_rgba("#22140C")
WOOD_DARK = hex_rgba("#341F13")
WOOD_MID = hex_rgba("#4A2E1D")
WOOD_LIGHT = hex_rgba("#613E28")

LEATHER_DEEP = hex_rgba("#2A160B")
LEATHER_DARK = hex_rgba("#442414")
LEATHER_MID = hex_rgba("#633720")
LEATHER_LIGHT = hex_rgba("#824C2F")
LEATHER_STITCH = hex_rgba("#9E6844")

AMBER_HALO = hex_rgba("#D97706")
GOLD_CRACK = hex_rgba("#FFD166")
GOLD_GLOW = hex_rgba("#FFB830")
CORE_WHITE = hex_rgba("#FFF6CC")


# ---------------------------------------------------------------------------
# Lightning Painting Helper
# ---------------------------------------------------------------------------

def draw_lightning_segment(
    base: Image.Image,
    glow: Image.Image,
    x0: int,
    y0: int,
    x1: int,
    y1: int,
    box: Tuple[int, int, int, int],
    core_pts: set,
    halo_pts: set,
) -> None:
    """Rasterize a crisp pixel-art lightning segment into core/halo point sets."""
    bx0, by0, bx1, by1 = box
    steps = max(abs(x1 - x0), abs(y1 - y0), 1)
    for i in range(steps + 1):
        t = i / steps
        px = int(round(x0 + (x1 - x0) * t))
        py = int(round(y0 + (y1 - y0) * t))
        if bx0 <= px < bx1 and by0 <= py < by1:
            core_pts.add((px, py))
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                nx, ny = px + dx, py + dy
                if bx0 <= nx < bx1 and by0 <= ny < by1:
                    halo_pts.add((nx, ny))


def paint_lightning_network(
    base: Image.Image,
    glow: Image.Image,
    polylines: List[List[Tuple[int, int]]],
    box: Tuple[int, int, int, int],
    hot_nodes: List[Tuple[int, int]] | None = None,
    transparent_bg: bool = False,
    halo_strength: float = 0.22,
    halo_glow_alpha: int = 36,
    tight_halo: bool = False,
    vein_color: RGBA = GOLD_CRACK,
) -> None:
    """Paint crisp 1px lightning cracks: contained amber halo + sharp gold/white core."""
    core_pts: set = set()
    halo_pts: set = set()
    for line in polylines:
        for i in range(len(line) - 1):
            x0, y0 = line[i]
            x1, y1 = line[i + 1]
            draw_lightning_segment(base, glow, x0, y0, x1, y1, box, core_pts, halo_pts)

    halo_only = halo_pts - core_pts
    hot_set = set(hot_nodes or [])

    # 1. Contained amber halo around cracks (only on solid blade surfaces; keep 3D sparks ultra-crisp!)
    if not transparent_bg and halo_strength > 0.0:
        for px, py in halo_only:
            if tight_halo:
                near_hot = any((px + dx, py + dy) in hot_set for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)))
                if not near_hot and ((px + py) % 2 != 0):
                    continue
                strength = halo_strength if near_hot else halo_strength * 0.65
                g_alpha = halo_glow_alpha if near_hot else int(halo_glow_alpha * 0.6)
            else:
                strength = halo_strength
                g_alpha = halo_glow_alpha
            cur = base.getpixel((px, py))
            set_px(base, px, py, lerp_rgb(cur, AMBER_HALO, strength))
            if g_alpha > 0:
                set_px(glow, px, py, (AMBER_HALO[0], AMBER_HALO[1], AMBER_HALO[2], g_alpha))

    # 2. Crisp 1px #FFD166 vein + warm-white #FFF6CC hot core
    for px, py in sorted(core_pts):
        is_hot = (px, py) in hot_set or ((px * 3 + py * 5) % 4 == 0)
        if transparent_bg:
            col = CORE_WHITE if is_hot else vein_color
            set_px(base, px, py, col)
            set_px(glow, px, py, col)
        else:
            set_px(base, px, py, lerp_rgb(vein_color, CORE_WHITE, 0.65 if is_hot else 0.15))
            set_px(glow, px, py, CORE_WHITE if is_hot else vein_color)


def engrave_metal_marks(
    base: Image.Image,
    marks: List[Tuple[int, int]],
    box: Tuple[int, int, int, int],
) -> None:
    """Engrave subtle dark-recessed forged runes/notches with a 1px micro-rim highlight."""
    bx0, by0, bx1, by1 = box
    mark_set = set(marks)
    for mx, my in marks:
        if bx0 <= mx < bx1 and by0 <= my < by1:
            cur = base.getpixel((mx, my))
            set_px(base, mx, my, lerp_rgb(cur, IRON_DEEP, 0.72))
            hx, hy = mx + 1, my + 1
            if bx0 <= hx < bx1 and by0 <= hy < by1 and (hx, hy) not in mark_set:
                hcur = base.getpixel((hx, hy))
                set_px(base, hx, hy, lerp_rgb(hcur, IRON_HILITE, 0.24))


def mirror_region_h(img: Image.Image, src_x: int, src_y: int, w: int, h: int, dst_x: int, dst_y: int) -> None:
    """Copy a region horizontally mirrored into another atlas slot."""
    for y in range(h):
        for x in range(w):
            col = img.getpixel((src_x + x, src_y + y))
            img.putpixel((dst_x + (w - 1 - x), dst_y + y), col)


# ---------------------------------------------------------------------------
# Procedural Hand-Shaded 64x64 Texture Generator
# ---------------------------------------------------------------------------

def build_textures() -> Tuple[Image.Image, Image.Image]:
    rng = random.Random(20261223)
    base = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))
    glow = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))

    # ------------------------------------------------------------------
    # 1. MAIN BLADE MURAL — WEST (-X): [0..18, 0..24]
    #    u=0 is outer front edge (-Z), u=17 is collar root (+Z)
    #    v=0 is upper horn (+Y), v=23 is lower beard (-Y)
    # ------------------------------------------------------------------
    for y in range(24):
        for x in range(18):
            # Forged iron gradient: slightly lighter near upper-outer bevel, darker near collar/recess
            u_norm = x / 17.0  # 0 = outer front, 1 = collar
            v_norm = y / 23.0  # 0 = top, 1 = bottom
            # Subtle hammered forging undulation + directional top-left sheen
            hammer = rng.uniform(-7.0, 7.0)
            sheen = (1.0 - u_norm) * 0.42 + (1.0 - abs(v_norm - 0.35)) * 0.28
            # Fuller recess groove around x=7..11
            fuller = -0.18 if (7 <= x <= 11 and 5 <= y <= 18) else 0.0
            t = max(0.0, min(1.0, 0.25 + sheen + fuller))
            col = lerp_rgb(IRON_DEEP, IRON_LIGHT, t)
            # Subtle forged diagonal striations
            if (x + y * 2) % 5 == 0:
                col = shade(col, -6)
            col = shade(col, hammer)
            # Crisp inner bevel highlight along the outer-most column (x=0..1)
            if x == 0:
                col = lerp_rgb(col, STEEL_MID, 0.48)
            elif x == 1:
                col = lerp_rgb(col, IRON_HILITE, 0.30)
            # Dark forge shadow right against collar seam (x=16..17)
            elif x >= 16:
                col = lerp_rgb(col, IRON_DEEP, 0.50)
            # Top & bottom forged rim highlights
            if y in (0, 23):
                col = lerp_rgb(col, IRON_HILITE, 0.35)
            set_px(base, x, y, col)

    # Subtle etched Nordic runes & forged battle notches in the dark steel (non-emissive)
    main_engravings = [
        # Upper-mid etched chevron/Tiwaz mark
        (13, 4), (14, 3), (15, 4), (14, 4), (14, 5), (14, 6),
        # Lower-mid etched angular rune notch
        (14, 15), (13, 16), (14, 17), (13, 18),
        # Subtle forged chisel nicks near spine/fuller
        (5, 6), (4, 7), (7, 13), (6, 14),
    ]
    engrave_metal_marks(base, main_engravings, (2, 1, 17, 23))

    # Ultra-crisp 1px branching lightning cracks radiating from collar root (x=17, y=10)
    # Contained #D97706 halo leaves >80% dark forged iron clean and keeps outer bevel untouched.
    main_cracks = [
        # Primary main crack from collar into center blade -> stops clean before outer edge
        [(17, 10), (13, 10), (10, 11), (6, 10), (3, 11)],
        # Fine upper branch sweeping toward upper horn
        [(13, 10), (10, 7), (7, 5), (4, 3), (2, 2)],
        # Fine lower Viking beard branch
        [(11, 11), (9, 15), (6, 18), (3, 21)],
        # Short delicate lower-front fork
        [(9, 15), (5, 16), (3, 16)],
    ]
    main_hot = [(17, 10), (13, 10), (10, 11), (7, 5), (6, 18), (3, 11), (2, 2), (3, 21)]
    paint_lightning_network(
        base, glow, main_cracks, (2, 1, 18, 23),
        hot_nodes=main_hot, halo_strength=0.20, halo_glow_alpha=32,
        tight_halo=True, vein_color=GOLD_CRACK,
    )

    # Mirror Main Blade into EAST (+X): [18..36, 0..24]
    mirror_region_h(base, 0, 0, 18, 24, 18, 0)
    mirror_region_h(glow, 0, 0, 18, 24, 18, 0)

    # ------------------------------------------------------------------
    # 2. COUNTER-BLADE MURAL — WEST (-X): [36..48, 0..18]
    #    u=0 (x=36) is collar root (-Z), u=11 (x=47) is outer back edge (+Z)
    #    v=0 is upper horn (+Y), v=17 is lower horn (-Y)
    # ------------------------------------------------------------------
    for ly in range(18):
        for lx in range(12):
            u_norm = lx / 11.0  # 0 = collar, 1 = outer back edge
            v_norm = ly / 17.0
            hammer = rng.uniform(-6.0, 6.0)
            sheen = u_norm * 0.40 + (1.0 - abs(v_norm - 0.35)) * 0.25
            t = max(0.0, min(1.0, 0.22 + sheen))
            col = lerp_rgb(IRON_DEEP, IRON_LIGHT, t)
            if (lx - ly * 2) % 5 == 0:
                col = shade(col, -5)
            col = shade(col, hammer)
            if lx == 11:
                col = lerp_rgb(col, STEEL_MID, 0.48)
            elif lx == 10:
                col = lerp_rgb(col, IRON_HILITE, 0.28)
            elif lx <= 1:
                col = lerp_rgb(col, IRON_DEEP, 0.48)
            if ly in (0, 17):
                col = lerp_rgb(col, IRON_HILITE, 0.30)
            set_px(base, 36 + lx, ly, col)

    # Subtle etched metal notches/runes on counter-blade dark steel
    back_engravings = [
        (38, 4), (39, 3), (39, 5),
        (38, 13), (39, 14),
        (43, 10), (44, 11),
    ]
    engrave_metal_marks(base, back_engravings, (37, 1, 46, 17))

    # Ultra-crisp 1px branching lightning cracks radiating from collar root (x=36, y=8)
    back_cracks = [
        [(36, 8), (40, 8), (44, 9)],
        [(40, 8), (43, 5), (45, 3)],
        [(40, 9), (43, 13), (45, 15)],
    ]
    back_hot = [(36, 8), (40, 8), (44, 9), (45, 3), (45, 15)]
    paint_lightning_network(
        base, glow, back_cracks, (36, 1, 46, 17),
        hot_nodes=back_hot, halo_strength=0.18, halo_glow_alpha=28,
        tight_halo=True, vein_color=GOLD_CRACK,
    )

    # Mirror Counter-Blade into EAST (+X): [48..60, 0..18]
    mirror_region_h(base, 36, 0, 12, 18, 48, 0)
    mirror_region_h(glow, 36, 0, 12, 18, 48, 0)

    # ------------------------------------------------------------------
    # 3. RAZOR SILVER BEVEL EDGES: [60..64, 0..24] and [36..60, 18..24]
    #    [60..64, 0..12]: Strip A — LEFT (x=60) = razor bright, RIGHT (x=63) = dark inner bevel
    #    [60..64, 12..24]: Strip B — LEFT (x=60) = dark inner bevel, RIGHT (x=63) = razor bright
    #    [36..48, 18..24]: Pure gleaming razor edge lip (for north/south/up/down thin faces)
    #    [48..60, 18..24]: Dark forged iron blade spine (for top/bottom/inner blade faces)
    # ------------------------------------------------------------------
    bevel_cols = [STEEL_GLINT, STEEL_BRIGHT, STEEL_MID, IRON_MID]
    for ly in range(12):
        # Metallic specular wave along the blade arc
        glint_wave = math.sin(ly * 0.65) * 14.0
        for lx in range(4):
            c_a = shade(bevel_cols[lx], glint_wave + rng.uniform(-4, 4))
            set_px(base, 60 + lx, ly, c_a)
            c_b = shade(bevel_cols[3 - lx], glint_wave + rng.uniform(-4, 4))
            set_px(base, 60 + lx, 12 + ly, c_b)

    # Outer silver bevel strips remain 100% pure gleaming steel (zero orange/yellow invasion).

    # [36..48, 18..24]: Gleaming razor steel edge face
    for ly in range(6):
        for lx in range(12):
            glint = 12.0 if (lx + ly) % 4 == 0 else -4.0
            c = lerp_rgb(STEEL_LIGHT, STEEL_GLINT, 0.55 if ly in (2, 3) else 0.25)
            set_px(base, 36 + lx, 18 + ly, shade(c, glint))

    # [48..60, 18..24]: Forged dark iron spine face
    for ly in range(6):
        for lx in range(12):
            c = lerp_rgb(IRON_DARK, IRON_LIGHT, 0.35 if ly in (0, 5) else 0.12)
            set_px(base, 48 + lx, 18 + ly, shade(c, rng.uniform(-6, 6)))

    # ------------------------------------------------------------------
    # 4. CENTRAL RUNIC PLATE (NORDIC 'X' RUNE): [0..12, 24..36]
    # ------------------------------------------------------------------
    for ly in range(12):
        for lx in range(12):
            on_outer = lx in (0, 11) or ly in (0, 11)
            on_bevel = lx in (1, 10) or ly in (1, 10)
            if on_outer:
                # Raised bronze/iron chamfered outer frame
                top_lit = (ly == 0 or lx == 0)
                col = BRONZE_LIGHT if top_lit else BRONZE_DARK
                col = shade(col, rng.uniform(-5, 5))
            elif on_bevel:
                # Inner dark recessed groove
                col = IRON_DEEP
            else:
                # Forged dark slate-iron field behind rune
                d_center = math.hypot(lx - 5.5, ly - 5.5) / 6.0
                col = lerp_rgb(IRON_MID, IRON_DEEP, d_center * 0.7)
                col = shade(col, rng.uniform(-5, 5))
            set_px(base, lx, 24 + ly, col)

    # Crisp, unmistakable glowing Nordic 'X' / Gebo rune (matching reference!)
    rune_lines = [
        [(3, 27), (8, 32)],
        [(8, 27), (3, 32)],
    ]
    rune_hot = [(5, 29), (6, 30), (5, 30), (6, 29), (3, 27), (8, 27), (3, 32), (8, 32)]
    paint_lightning_network(
        base, glow, rune_lines, (1, 25, 11, 35),
        hot_nodes=rune_hot, halo_strength=0.36, halo_glow_alpha=70,
    )

    # ------------------------------------------------------------------
    # 5. COLLAR BLOCK & CHEEK CLAMPS: [12..24, 24..36]
    # ------------------------------------------------------------------
    for ly in range(12):
        for lx in range(12):
            border = lx in (0, 11) or ly in (0, 11)
            if border:
                col = IRON_HILITE if (ly == 0 or lx == 0) else IRON_DEEP
            else:
                col = lerp_rgb(IRON_DARK, IRON_MID, (1.0 - ly / 11.0) * 0.65)
            # Subtle riveted strap bands
            if ly in (2, 9) and 2 <= lx <= 9:
                col = lerp_rgb(col, BRONZE_MID, 0.45)
            col = shade(col, rng.uniform(-5, 5))
            set_px(base, 12 + lx, 24 + ly, col)

    # ------------------------------------------------------------------
    # 6. COLLAR LIPS & RIVET STUDS: [24..32, 24..36]
    #    [24..32, 24..30]: Aged bronze & iron flange trim
    #    [24..32, 30..36]: Forged iron bolt/rivet studs (bright specular head)
    # ------------------------------------------------------------------
    for ly in range(6):
        for lx in range(8):
            t = 0.75 if ly == 1 else (0.15 if ly in (0, 5) else 0.48)
            col = lerp_rgb(BRONZE_DEEP, BRONZE_HILITE, t)
            if lx in (0, 7):
                col = shade(col, -18)
            set_px(base, 24 + lx, 24 + ly, shade(col, rng.uniform(-5, 5)))

    for ly in range(6):
        for lx in range(8):
            # Bright chamfered iron stud head
            d = math.hypot((lx % 4) - 1.5, (ly % 3) - 1.0)
            col = lerp_rgb(STEEL_BRIGHT, IRON_DARK, min(1.0, d / 2.2))
            set_px(base, 24 + lx, 30 + ly, col)

    # ------------------------------------------------------------------
    # 7. BLADE SPINE & EXTRA COLLAR FACES: [0..32, 36..44]
    #    [0..24, 36..44]: Dark forged iron bevel/cheek textures
    #    [24..32, 36..44]: Collar front/back/top/bottom iron socket faces
    # ------------------------------------------------------------------
    for ly in range(8):
        for lx in range(24):
            edge = ly in (0, 7)
            col = lerp_rgb(IRON_DARK, IRON_HILITE, 0.65 if edge else 0.25)
            if lx % 6 == 0:
                col = shade(col, -10)
            set_px(base, lx, 36 + ly, shade(col, rng.uniform(-5, 5)))

    for ly in range(8):
        for lx in range(8):
            edge = lx in (0, 7) or ly in (0, 7)
            col = BRONZE_MID if edge else IRON_DARK
            if lx in (3, 4) and ly in (3, 4):
                col = IRON_HILITE
            set_px(base, 24 + lx, 36 + ly, shade(col, rng.uniform(-4, 4)))

    # ------------------------------------------------------------------
    # 8. DARK OAK WOOD SHAFT: [32..40, 24..44]
    #    Rich vertical wood grain with darker side edges and organic knots
    # ------------------------------------------------------------------
    for ly in range(20):
        for lx in range(8):
            # Two 4px-wide shaft faces side-by-side (lx 0..3 and 4..7)
            local_x = lx % 4
            # Cylindrical bevel shading across 4px width
            cyl = [0.22, 0.72, 0.58, 0.18][local_x]
            grain = math.sin(ly * 0.9 + local_x * 1.7) * 0.16 + rng.uniform(-0.08, 0.08)
            # Subtle wood knot at ly=6 and ly=14
            if (local_x == 2 and ly in (6, 7)) or (local_x == 1 and ly in (14, 15)):
                grain -= 0.35
            t = max(0.0, min(1.0, cyl + grain))
            col = lerp_rgb(WOOD_DEEP, WOOD_LIGHT, t)
            # Ambient occlusion darkening at top/bottom of shaft
            if ly in (0, 1, 18, 19):
                col = lerp_rgb(col, WOOD_DEEP, 0.45)
            set_px(base, 32 + lx, 24 + ly, col)

    # ------------------------------------------------------------------
    # 9. LEATHER GRIP WRAPS: [40..48, 24..38]
    #    Diagonal folded leather strips with stitched seams & crease shadows
    # ------------------------------------------------------------------
    for ly in range(14):
        for lx in range(8):
            local_x = lx % 4
            # Diagonal wrap band pattern (3px pitch)
            diag = (ly * 2 + local_x) % 5
            if diag == 0:
                # Deep crease between overlapping leather straps
                col = LEATHER_DEEP
            elif diag == 1:
                # Bright upper folded lip of strap
                col = LEATHER_LIGHT if local_x in (1, 2) else LEATHER_MID
            elif diag == 4:
                # Lower tucked edge shadow
                col = LEATHER_DARK
            else:
                # Main supple leather body
                col = lerp_rgb(LEATHER_DARK, LEATHER_LIGHT, 0.65 if local_x in (1, 2) else 0.32)
            # Subtle stitching dots along seam
            if diag == 2 and (ly + lx) % 3 == 0:
                col = lerp_rgb(col, LEATHER_STITCH, 0.35)
            set_px(base, 40 + lx, 24 + ly, shade(col, rng.uniform(-4, 4)))

    # ------------------------------------------------------------------
    # 10. METALLIC RINGS, BOLSTER & TOP FINIAL: [48..56, 24..38]
    #     [48..56, 24..31]: Bronze-trimmed forged iron rings
    #     [48..56, 31..38]: Forged iron bolster & top cap metal
    # ------------------------------------------------------------------
    for ly in range(7):
        for lx in range(8):
            local_x = lx % 4
            cyl = 0.85 if local_x == 1 else (0.55 if local_x == 2 else 0.22)
            if ly in (0, 6):
                col = lerp_rgb(IRON_DEEP, IRON_MID, cyl)
            elif ly in (2, 3, 4):
                # Warm aged bronze band with metallic glint
                col = lerp_rgb(BRONZE_DEEP, BRONZE_HILITE, cyl)
            else:
                col = lerp_rgb(IRON_DARK, IRON_HILITE, cyl)
            # Small iron rivet on mid ring
            if ly == 3 and local_x == 2:
                col = STEEL_LIGHT
            set_px(base, 48 + lx, 24 + ly, shade(col, rng.uniform(-4, 4)))

    for ly in range(7):
        for lx in range(8):
            local_x = lx % 4
            cyl = 0.80 if local_x == 1 else (0.52 if local_x == 2 else 0.20)
            col = lerp_rgb(IRON_DEEP, STEEL_MID, cyl * 0.85)
            if ly in (0, 6):
                col = lerp_rgb(col, BRONZE_LIGHT, 0.55)
            set_px(base, 48 + lx, 31 + ly, shade(col, rng.uniform(-5, 5)))

    # ------------------------------------------------------------------
    # 11. SCULPTED HEAVY POMMEL: [56..64, 24..38]
    #     Heavy forged iron facets, bronze rim, and glowing amber rune core!
    # ------------------------------------------------------------------
    for ly in range(14):
        for lx in range(8):
            on_edge = lx in (0, 7) or ly in (0, 13)
            on_trim = ly in (2, 11)
            if on_edge:
                col = BRONZE_MID if (ly == 0 or lx == 0) else IRON_DEEP
            elif on_trim:
                col = BRONZE_LIGHT if lx in (2, 3, 4, 5) else BRONZE_DARK
            else:
                d = abs(lx - 3.5) / 3.5
                col = lerp_rgb(IRON_LIGHT, IRON_DEEP, d * 0.78)
            set_px(base, 56 + lx, 24 + ly, shade(col, rng.uniform(-4, 4)))

    # Glowing amber/gold Nordic diamond rune mark on pommel center
    pommel_rune = [
        [(59, 30), (60, 29), (61, 30), (60, 31), (59, 30)],
    ]
    paint_lightning_network(base, glow, pommel_rune, (57, 27, 63, 34), hot_nodes=[(60, 30)])

    # ------------------------------------------------------------------
    # 12. CAPS (END FACES FOR HANDLE, RINGS, POMMEL, FINIAL): [40..64, 38..44]
    # ------------------------------------------------------------------
    for ly in range(6):
        for lx in range(24):
            if lx < 8:
                # Wood/leather end cap
                col = WOOD_DARK if (lx in (0, 7) or ly in (0, 5)) else WOOD_MID
            elif lx < 16:
                # Bronze cap
                col = BRONZE_DARK if (lx in (8, 15) or ly in (0, 5)) else BRONZE_LIGHT
            else:
                # Steel/iron pommel & finial top cap
                col = IRON_DARK if (lx in (16, 23) or ly in (0, 5)) else STEEL_MID
            set_px(base, 40 + lx, 38 + ly, shade(col, rng.uniform(-4, 4)))

    # ------------------------------------------------------------------
    # 13. 3D EMISSIVE LIGHTNING SPARKS (TRANSPARENT BG): Y = 44..64
    #     Ultra-crisp 1px jagged crackling arcs (~22-25% lighter at tips so blade silhouette stays clean)
    #     Card 1: [0..20, 44..64]   — Main upper horn crackling arc
    #     Card 2: [20..40, 44..64]  — Main lower beard crackling arc
    #     Card 3: [40..60, 44..64]  — Back counter-blade crackling arc
    # ------------------------------------------------------------------
    spark1 = [
        [(17, 61), (14, 57), (15, 53), (11, 49), (7, 47)],
        [(11, 49), (8, 51)],
    ]
    paint_lightning_network(
        base, glow, spark1, (0, 44, 20, 64),
        hot_nodes=[(14, 57), (11, 49), (7, 47)],
        transparent_bg=True,
        vein_color=GOLD_CRACK,
    )
    for sx, sy in ((16, 49), (12, 56)):
        set_px(base, sx, sy, GOLD_CRACK)
        set_px(glow, sx, sy, CORE_WHITE)

    spark2 = [
        [(37, 47), (34, 51), (35, 55), (30, 58), (27, 61)],
        [(35, 55), (31, 54)],
    ]
    paint_lightning_network(
        base, glow, spark2, (20, 44, 40, 64),
        hot_nodes=[(34, 51), (35, 55), (30, 58)],
        transparent_bg=True,
        vein_color=GOLD_CRACK,
    )
    for sx, sy in ((26, 49), (36, 59)):
        set_px(base, sx, sy, GOLD_CRACK)
        set_px(glow, sx, sy, CORE_WHITE)

    spark3 = [
        [(43, 57), (47, 53), (46, 49), (51, 47), (54, 48)],
        [(47, 53), (51, 55), (54, 58)],
    ]
    paint_lightning_network(
        base, glow, spark3, (40, 44, 60, 64),
        hot_nodes=[(47, 53), (51, 47), (54, 58)],
        transparent_bg=True,
        vein_color=GOLD_CRACK,
    )
    for sx, sy in ((45, 47), (55, 53)):
        set_px(base, sx, sy, GOLD_CRACK)
        set_px(glow, sx, sy, CORE_WHITE)

    return base, glow


# ---------------------------------------------------------------------------
# Geometry Construction Helpers (Per-Face UV, Strict Layering)
# ---------------------------------------------------------------------------

def face_uv(u: int, v: int, uw: int, vh: int) -> Dict[str, List[int]]:
    assert 0 <= u < TEX_W and 0 <= v < TEX_H, f"UV origin out of bounds: {(u, v)}"
    assert uw > 0 and vh > 0, f"UV size must be positive: {(uw, vh)}"
    assert u + uw <= TEX_W and v + vh <= TEX_H, f"UV exceeds 64x64: {(u, v, uw, vh)}"
    return {"uv": [u, v], "uv_size": [uw, vh]}


def make_cube(
    origin: Tuple[float, float, float],
    size: Tuple[float, float, float],
    uv_faces: Dict[str, Tuple[int, int, int, int]],
    pivot: Tuple[float, float, float] | None = None,
    rotation: Tuple[float, float, float] | None = None,
) -> Dict:
    cube: Dict = {
        "origin": [round(origin[0], 4), round(origin[1], 4), round(origin[2], 4)],
        "size": [round(size[0], 4), round(size[1], 4), round(size[2], 4)],
        "uv": {face: face_uv(*rect) for face, rect in uv_faces.items()},
    }
    if pivot is not None:
        cube["pivot"] = [round(pivot[0], 4), round(pivot[1], 4), round(pivot[2], 4)]
    if rotation is not None:
        cube["rotation"] = [round(rotation[0], 4), round(rotation[1], 4), round(rotation[2], 4)]
    return cube


def centered_x(tx: float, y0: float, z0: float, sy: float, sz: float) -> Tuple[Tuple[float, float, float], Tuple[float, float, float]]:
    return (-tx / 2.0, y0, z0), (tx, sy, sz)


def shaft_box(w: float, y0: float, sy: float) -> Tuple[Tuple[float, float, float], Tuple[float, float, float]]:
    return (-w / 2.0, y0, -w / 2.0), (w, sy, w)


def uniform_faces(
    side: Tuple[int, int, int, int],
    cap: Tuple[int, int, int, int],
    alt_side: Tuple[int, int, int, int] | None = None,
) -> Dict[str, Tuple[int, int, int, int]]:
    s2 = alt_side or side
    return {
        "north": side,
        "south": side,
        "west": s2,
        "east": s2,
        "up": cap,
        "down": cap,
    }


def main_blade_uv(z0: float, z1: float, y0: float, y1: float) -> Dict[str, Tuple[int, int, int, int]]:
    """
    Map a main-blade body cube's west (-X) and east (+X) faces onto the
    continuous 18x24 main-blade mural (and its mirrored east twin).
    World window mapped to [0..18, 0..24]: z in [-10.8, -2.2], y in [11.0, 25.5].
    """
    z_min, z_max = -10.8, -2.2
    y_min, y_max = 11.0, 25.5

    u0 = clamp((z0 - z_min) / (z_max - z_min) * 18, 0, 16)
    u1 = clamp((z1 - z_min) / (z_max - z_min) * 18, u0 + 2, 18)
    v0 = clamp((y_max - y1) / (y_max - y_min) * 24, 0, 22)
    v1 = clamp((y_max - y0) / (y_max - y_min) * 24, v0 + 2, 24)

    uw = u1 - u0
    vh = v1 - v0
    # East mirror inside [18..36, 0..24]
    u_east = 36 - u1

    spine = (48, 18, 12, 6)
    cheek = (0, 36, 12, 8)
    return {
        "west": (u0, v0, uw, vh),
        "east": (u_east, v0, uw, vh),
        "north": cheek,
        "south": spine,
        "up": spine,
        "down": spine,
    }


def back_blade_uv(z0: float, z1: float, y0: float, y1: float) -> Dict[str, Tuple[int, int, int, int]]:
    """
    Map a counter-blade body cube's west (-X) and east (+X) faces onto the
    continuous 12x18 counter-blade mural [36..48, 0..18] and its mirrored twin [48..60, 0..18].
    World window: z in [2.2, 8.0], y in [15.8, 24.2].
    """
    z_min, z_max = 2.2, 8.0
    y_min, y_max = 15.8, 24.2

    lu0 = clamp((z0 - z_min) / (z_max - z_min) * 12, 0, 10)
    lu1 = clamp((z1 - z_min) / (z_max - z_min) * 12, lu0 + 2, 12)
    v0 = clamp((y_max - y1) / (y_max - y_min) * 18, 0, 16)
    v1 = clamp((y_max - y0) / (y_max - y_min) * 18, v0 + 2, 18)

    uw = lu1 - lu0
    vh = v1 - v0
    u_west = 36 + lu0
    u_east = 48 + (12 - lu1)

    spine = (48, 18, 12, 6)
    return {
        "west": (u_west, v0, uw, vh),
        "east": (u_east, v0, uw, vh),
        "north": spine,
        "south": spine,
        "up": spine,
        "down": spine,
    }


def main_edge_uv(v_start: int = 0, vh: int = 12) -> Dict[str, Tuple[int, int, int, int]]:
    """Beveled razor edge for main (-Z) blade: gleaming white-silver on outer (-Z) lip."""
    razor = (36, 18, 12, 6)
    inner = (48, 18, 12, 6)
    return {
        "west": (60, 12 + v_start, 4, vh),  # Outer -Z edge = gleaming silver
        "east": (60, v_start, 4, vh),       # Outer -Z edge = gleaming silver
        "north": razor,                     # Outer cutting lip (-Z)
        "south": inner,
        "up": razor,
        "down": razor,
    }


def back_edge_uv(v_start: int = 0, vh: int = 12) -> Dict[str, Tuple[int, int, int, int]]:
    """Beveled razor edge for counter (+Z) blade: gleaming white-silver on outer (+Z) lip."""
    razor = (36, 18, 12, 6)
    inner = (48, 18, 12, 6)
    return {
        "west": (60, v_start, 4, vh),       # Outer +Z edge = gleaming silver
        "east": (60, 12 + v_start, 4, vh),  # Outer +Z edge = gleaming silver
        "north": inner,
        "south": razor,                     # Outer cutting lip (+Z)
        "up": razor,
        "down": razor,
    }


def spark_uv(card_x: int) -> Dict[str, Tuple[int, int, int, int]]:
    """Ultra-thin 3D emissive lightning card; thin 0.05 edges map to transparent [63, 63]."""
    trans = (62, 62, 2, 2)
    return {
        "west": (card_x, 44, 20, 20),
        "east": (card_x, 44, 20, 20),
        "north": trans,
        "south": trans,
        "up": trans,
        "down": trans,
    }


# ---------------------------------------------------------------------------
# Build Full AAA Geometry (47 cubes, ZERO Z-fighting)
# ---------------------------------------------------------------------------

def build_geometry() -> Dict:
    root_cubes: List[Dict] = []
    head_cubes: List[Dict] = []
    spark_cubes: List[Dict] = []

    # UV shortcuts for handle
    wood_uv = uniform_faces((32, 24, 4, 20), (40, 38, 8, 6), (36, 24, 4, 20))
    leather_uv_a = uniform_faces((40, 24, 4, 14), (40, 38, 8, 6), (44, 24, 4, 14))
    leather_uv_b = uniform_faces((44, 24, 4, 14), (40, 38, 8, 6), (40, 24, 4, 14))
    ring_uv = uniform_faces((48, 24, 4, 7), (48, 38, 8, 6), (52, 24, 4, 7))
    bolster_uv = uniform_faces((48, 31, 4, 7), (56, 38, 8, 6), (52, 31, 4, 7))
    pommel_uv = uniform_faces((56, 24, 8, 14), (56, 38, 8, 6))
    bronze_band_uv = uniform_faces((24, 24, 8, 6), (48, 38, 8, 6))
    rivet_uv = uniform_faces((24, 30, 4, 6), (28, 30, 4, 6))

    # ==================================================================
    # BONE 1: axe_root (Shaft, Leather Wraps, Rings, Sculpted Pommel, Finial)
    # Total span: y = -3.8 to y = 24.85 (~28.65px)
    # ==================================================================
    # 1. Main dark oak shaft (1.6 x 1.6)
    root_cubes.append(make_cube(*shaft_box(1.60, 0.0, 22.3), wood_uv))

    # 2-6. Heavy sculpted pommel at base (y = -3.8..0.0)
    root_cubes.append(make_cube(*shaft_box(1.15, -3.8, 0.65), bolster_uv))       # bottom iron stud
    root_cubes.append(make_cube(*shaft_box(2.05, -3.15, 0.75), bolster_uv))      # lower chamfered block
    root_cubes.append(make_cube(*shaft_box(2.60, -2.40, 1.65), pommel_uv))       # heavy forged rune housing
    root_cubes.append(make_cube(*shaft_box(2.84, -1.85, 0.55), bronze_band_uv))  # raised bronze collar band
    root_cubes.append(make_cube(*shaft_box(2.10, -0.75, 0.85), ring_uv))         # pommel neck ferrule

    # 7-8. Lower grip leather wraps (1.9 x 1.9, distinct stacked wraps)
    root_cubes.append(make_cube(*shaft_box(1.90, 0.55, 2.75), leather_uv_a))
    root_cubes.append(make_cube(*shaft_box(1.92, 3.55, 2.65), leather_uv_b))

    # 9. Mid-shaft bronze/iron divider ring (2.1 x 2.1)
    root_cubes.append(make_cube(*shaft_box(2.10, 6.45, 1.10), ring_uv))

    # 10-11. Upper grip leather wraps (1.9 x 1.9)
    root_cubes.append(make_cube(*shaft_box(1.90, 8.35, 2.85), leather_uv_a))
    root_cubes.append(make_cube(*shaft_box(1.92, 11.45, 2.55), leather_uv_b))

    # 12. Upper shaft iron ring (2.1 x 2.1)
    root_cubes.append(make_cube(*shaft_box(2.10, 14.30, 0.95), ring_uv))

    # 13. Heavy forged head bolster collar below socket (2.25 x 2.25)
    root_cubes.append(make_cube(*shaft_box(2.25, 16.35, 1.40), bolster_uv))

    # 14-16. Stepped metallic top finial above the collar (y = 22.3..24.85)
    root_cubes.append(make_cube(*shaft_box(2.10, 22.30, 0.95), ring_uv))
    root_cubes.append(make_cube(*shaft_box(1.65, 23.25, 1.00), bolster_uv))
    root_cubes.append(make_cube(*shaft_box(1.10, 24.25, 0.60), bronze_band_uv))

    # ==================================================================
    # BONE 2: axe_head (Collar, Rune Plates, Rivets, Blades, Edges, Sparks)
    # Strict X-thickness hierarchy:
    #   Collar: 2.60 | Lips: 2.78 | Rune Plate: 2.90 | Rivets: 3.16 | Clamps: 1.90
    #   Inner Neck: 1.40 | Gussets: 1.26 | Mid Core: 1.10 | Flares: 0.96 | Tips: 0.88
    #   Beveled Cutting Edge: alternating 0.55 / 0.51
    #   3D Lightning Sparks: 0.05
    # ==================================================================

    # --- Central Socket / Runic Collar (10 cubes) ---
    collar_uv = {
        "west": (12, 24, 12, 12),
        "east": (12, 24, 12, 12),
        "north": (24, 36, 8, 8),
        "south": (24, 36, 8, 8),
        "up": (24, 36, 8, 8),
        "down": (24, 36, 8, 8),
    }
    rune_plate_uv = {
        "west": (0, 24, 12, 12),
        "east": (0, 24, 12, 12),
        "north": (24, 24, 8, 6),
        "south": (24, 24, 8, 6),
        "up": (24, 24, 8, 6),
        "down": (24, 24, 8, 6),
    }
    clamp_uv = uniform_faces((12, 24, 12, 12), (0, 36, 12, 8))

    # 17. Central socket block (X = 2.60)
    head_cubes.append(make_cube(*centered_x(2.60, 17.70, -2.30, 4.60, 4.60), collar_uv))
    # 18. Raised runic side plates with glowing 'X' rune (X = 2.90)
    head_cubes.append(make_cube(*centered_x(2.90, 18.25, -1.75, 3.50, 3.50), rune_plate_uv))
    # 19-20. Raised upper & lower collar trim flanges (X = 2.78)
    head_cubes.append(make_cube(*centered_x(2.78, 21.85, -2.50, 0.60, 5.00), bronze_band_uv))
    head_cubes.append(make_cube(*centered_x(2.78, 17.55, -2.50, 0.60, 5.00), bronze_band_uv))

    # 21-24. 4 lateral corner rivets protruding cleanly on both sides (X = 3.16)
    for ry in (18.25, 21.25):
        for rz in (-2.05, 1.55):
            head_cubes.append(make_cube(*centered_x(3.16, ry, rz, 0.50, 0.50), rivet_uv))

    # 25-26. Forged front & back cheek mounting clamps (X = 1.90)
    head_cubes.append(make_cube(*centered_x(1.90, 18.55, -3.70, 2.90, 1.50), clamp_uv))
    head_cubes.append(make_cube(*centered_x(1.90, 18.75, 2.20, 2.50, 1.25), clamp_uv))

    # --- Main Bearded Blade (Front, -Z) (12 cubes) ---
    # 27. Inner forged blade neck (X = 1.40)
    head_cubes.append(make_cube(*centered_x(1.40, 18.15, -5.60, 3.70, 3.40), main_blade_uv(-5.6, -2.2, 18.15, 21.85)))

    # 28-29. Upper & lower neck transition gussets (X = 1.26) — eliminates boxy step
    head_cubes.append(make_cube(
        *centered_x(1.26, 20.50, -6.90, 2.40, 2.70),
        main_blade_uv(-6.9, -4.2, 20.5, 22.9),
        pivot=(0.0, 20.8, -4.4),
        rotation=(-16.0, 0.0, 0.0),
    ))
    head_cubes.append(make_cube(
        *centered_x(1.26, 16.40, -6.90, 2.50, 2.70),
        main_blade_uv(-6.9, -4.2, 16.4, 18.9),
        pivot=(0.0, 18.5, -4.4),
        rotation=(16.0, 0.0, 0.0),
    ))

    # 30. Mid forged blade core body (X = 1.10)
    head_cubes.append(make_cube(*centered_x(1.10, 16.20, -9.70, 6.40, 4.80), main_blade_uv(-9.7, -4.9, 16.2, 22.6)))

    # 31. Upper flared blade curve (X = 0.96)
    head_cubes.append(make_cube(
        *centered_x(0.96, 20.40, -9.90, 4.10, 4.10),
        main_blade_uv(-9.9, -5.8, 20.4, 24.5),
        pivot=(0.0, 21.0, -6.0),
        rotation=(-18.0, 0.0, 0.0),
    ))
    # 32. Upper aggressive horn crest (X = 0.88)
    head_cubes.append(make_cube(
        *centered_x(0.88, 22.70, -10.10, 2.90, 3.10),
        main_blade_uv(-10.1, -7.0, 22.7, 25.6),
        pivot=(0.0, 23.0, -7.5),
        rotation=(-32.0, 0.0, 0.0),
    ))

    # 33. Lower flared bearded curve (X = 0.96)
    head_cubes.append(make_cube(
        *centered_x(0.96, 13.10, -9.85, 4.50, 4.15),
        main_blade_uv(-9.85, -5.7, 13.1, 17.6),
        pivot=(0.0, 17.0, -6.2),
        rotation=(18.0, 0.0, 0.0),
    ))
    # 34. Lower Viking beard sweep & inward hook (X = 0.88)
    head_cubes.append(make_cube(
        *centered_x(0.88, 10.90, -9.45, 3.40, 3.45),
        main_blade_uv(-9.45, -6.0, 10.9, 14.3),
        pivot=(0.0, 14.0, -7.0),
        rotation=(33.0, 0.0, 0.0),
    ))

    # 35-39. Continuous Beveled Silver Razor Edge for Main Blade (alternating X = 0.55 / 0.51)
    # Cleanly mitered arc with zero steps/notches from upper horn to lower Viking beard tip!
    head_cubes.append(make_cube(
        *centered_x(0.55, 22.75, -11.00, 3.30, 2.15),
        main_edge_uv(0, 10),
        pivot=(0.0, 23.2, -9.9),
        rotation=(-31.0, 0.0, 0.0),
    ))
    head_cubes.append(make_cube(
        *centered_x(0.51, 20.15, -11.35, 3.65, 2.25),
        main_edge_uv(1, 10),
        pivot=(0.0, 20.6, -10.3),
        rotation=(-15.0, 0.0, 0.0),
    ))
    head_cubes.append(make_cube(
        *centered_x(0.55, 16.50, -11.50, 4.45, 2.30),
        main_edge_uv(0, 12),
    ))
    head_cubes.append(make_cube(
        *centered_x(0.51, 13.05, -11.30, 4.15, 2.25),
        main_edge_uv(2, 10),
        pivot=(0.0, 16.7, -10.3),
        rotation=(16.0, 0.0, 0.0),
    ))
    head_cubes.append(make_cube(
        *centered_x(0.55, 10.60, -10.95, 3.35, 2.15),
        main_edge_uv(0, 10),
        pivot=(0.0, 13.6, -9.8),
        rotation=(32.0, 0.0, 0.0),
    ))

    # --- Compact Curved Counter-Blade (Back, +Z) (7 cubes) ---
    # 40. Back inner forged neck (X = 1.40)
    head_cubes.append(make_cube(*centered_x(1.40, 18.60, 2.20, 2.80, 2.60), back_blade_uv(2.2, 4.8, 18.6, 21.4)))
    # 41. Back mid forged core (X = 1.10)
    head_cubes.append(make_cube(*centered_x(1.10, 17.55, 4.25, 4.90, 3.25), back_blade_uv(4.25, 7.5, 17.55, 22.45)))
    # 42. Back upper curved horn (X = 0.96)
    head_cubes.append(make_cube(
        *centered_x(0.96, 20.45, 4.95, 3.35, 2.85),
        back_blade_uv(4.95, 7.8, 20.45, 23.8),
        pivot=(0.0, 21.0, 5.5),
        rotation=(21.0, 0.0, 0.0),
    ))
    # 43. Back lower curved horn (X = 0.96)
    head_cubes.append(make_cube(
        *centered_x(0.96, 16.20, 4.95, 3.35, 2.85),
        back_blade_uv(4.95, 7.8, 16.2, 19.55),
        pivot=(0.0, 19.0, 5.5),
        rotation=(-21.0, 0.0, 0.0),
    ))

    # 44-46. Continuous Curved Beveled Razor Edge for Counter-Blade (welded crescent arc!)
    head_cubes.append(make_cube(
        *centered_x(0.55, 21.10, 6.80, 3.20, 1.85),
        back_edge_uv(0, 10),
        pivot=(0.0, 21.6, 7.8),
        rotation=(23.0, 0.0, 0.0),
    ))
    head_cubes.append(make_cube(
        *centered_x(0.51, 17.85, 7.05, 4.30, 1.85),
        back_edge_uv(0, 12),
    ))
    head_cubes.append(make_cube(
        *centered_x(0.55, 15.70, 6.80, 3.20, 1.85),
        back_edge_uv(2, 10),
        pivot=(0.0, 18.4, 7.8),
        rotation=(-23.0, 0.0, 0.0),
    ))

    # ==================================================================
    # BONE 3: sparks (3D Emissive Lightning Spark Planes, child of axe_head)
    # Positioned to frame the blade contours dramatically without obscuring the steel!
    # ==================================================================
    # 47. Spark 1: Upper main horn crackling arc
    spark_cubes.append(make_cube(
        (0.76, 20.60, -13.20),
        (0.05, 7.60, 7.60),
        spark_uv(0),
        pivot=(0.78, 24.4, -9.4),
        rotation=(-12.0, 16.0, 0.0),
    ))
    # 48. Spark 2: Lower main beard crackling arc
    spark_cubes.append(make_cube(
        (-0.81, 9.20, -12.60),
        (0.05, 7.60, 7.60),
        spark_uv(20),
        pivot=(-0.78, 13.0, -8.8),
        rotation=(14.0, -16.0, 0.0),
    ))
    # 49. Spark 3: Back counter-blade outer crescent wisp
    spark_cubes.append(make_cube(
        (0.74, 16.80, 4.80),
        (0.05, 7.20, 6.80),
        spark_uv(40),
        pivot=(0.76, 20.4, 8.2),
        rotation=(6.0, -18.0, 0.0),
    ))

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.thunderfang_axe",
                    "texture_width": TEX_W,
                    "texture_height": TEX_H,
                    "visible_bounds_width": 3.0,
                    "visible_bounds_height": 3.0,
                    "visible_bounds_offset": [0, 0.9, 0],
                },
                "bones": [
                    {
                        "name": "axe_root",
                        "pivot": [0, 8, 0],
                        "cubes": root_cubes,
                    },
                    {
                        "name": "axe_head",
                        "parent": "axe_root",
                        "pivot": [0, 20, 0],
                        "cubes": head_cubes,
                    },
                    {
                        "name": "sparks",
                        "parent": "axe_head",
                        "pivot": [0, 20, 0],
                        "cubes": spark_cubes,
                    },
                ],
            }
        ],
    }
    return geo


def main() -> None:
    GEO_OUT.parent.mkdir(parents=True, exist_ok=True)
    TEX_OUT.parent.mkdir(parents=True, exist_ok=True)

    base_img, glow_img = build_textures()
    geo = build_geometry()

    GEO_OUT.write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")
    base_img.save(TEX_OUT)
    glow_img.save(GLOW_OUT)

    bones = geo["minecraft:geometry"][0]["bones"]
    total_cubes = sum(len(b["cubes"]) for b in bones)
    print(f"Generated Thunderfang Axe AAA assets successfully:")
    print(f"  Total cubes : {total_cubes} ({len(bones[0]['cubes'])} axe_root + {len(bones[1]['cubes'])} axe_head + {len(bones[2]['cubes'])} sparks)")
    print(f"  Geometry    : {GEO_OUT}")
    print(f"  Texture     : {TEX_OUT} ({base_img.size[0]}x{base_img.size[1]})")
    print(f"  Glowmask    : {GLOW_OUT} ({glow_img.size[0]}x{glow_img.size[1]})")


if __name__ == "__main__":
    main()
