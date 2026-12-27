#!/usr/bin/env python3
"""
AAA Procedural Generator for Ember Recurve Bow (Colmillo de Ascua - Ember Ranger Set).

Generates from scratch:
  - src/main/resources/assets/elemental_regalia/geo/item/ember_recurve_bow.geo.json
  - src/main/resources/assets/elemental_regalia/textures/item/ember_recurve_bow.png (64x64)
  - src/main/resources/assets/elemental_regalia/textures/item/ember_recurve_bow_glowmask.png (64x64)

Coordinate convention (matches held-item orientation in Elemental Regalia):
  - Y axis: vertical bow axis (~27.0px tall, grip center & bow_root pivot at [0, 8, 0])
  - -Z axis: front of the bow (limb belly, forward bone fangs & recurve tips face target)
  - +Z axis: back of the bow (incandescent bowstring faces archer)
  - X axis: strict non-overlapping thickness hierarchy -> ZERO Z-fighting
"""

from __future__ import annotations

import json
import math
import shutil
from pathlib import Path
from typing import Dict, List, Tuple

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "elemental_regalia"
GEO_OUT = ASSETS / "geo" / "item" / "ember_recurve_bow.geo.json"
TEX_OUT = ASSETS / "textures" / "item" / "ember_recurve_bow.png"
ICON_BACKUP = ASSETS / "textures" / "item" / "ember_recurve_bow_icon.png"
GLOW_OUT = ASSETS / "textures" / "item" / "ember_recurve_bow_glowmask.png"

TEX_W = 64
TEX_H = 64

RGBA = Tuple[int, int, int, int]


# ---------------------------------------------------------------------------
# Color & Pixel Helpers (Clean Directional Shading — ZERO Mottled Noise)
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


def set_px(img: Image.Image, x: int, y: int, col: RGBA) -> None:
    if 0 <= x < TEX_W and 0 <= y < TEX_H:
        img.putpixel((x, y), col)


def mirror_region_h(img: Image.Image, src_x: int, src_y: int, w: int, h: int, dst_x: int, dst_y: int) -> None:
    for y in range(h):
        for x in range(w):
            img.putpixel((dst_x + (w - 1 - x), dst_y + y), img.getpixel((src_x + x, src_y + y)))


# Palette — Ember Ranger Recurve Bow (SPEC 7.1 + render.jpg / sheet.jpg)
WOOD_DEEP = hex_rgba("#27180E")
WOOD_DARK = hex_rgba("#3B2618")
WOOD_MID = hex_rgba("#4E321E")
WOOD_LIGHT = hex_rgba("#5C3A21")
WOOD_HILITE = hex_rgba("#764D2F")

LEATHER_DEEP = hex_rgba("#1E1109")
LEATHER_DARK = hex_rgba("#331D11")
LEATHER_MID = hex_rgba("#4B2B1A")
LEATHER_LIGHT = hex_rgba("#643B24")
LEATHER_SEAM = hex_rgba("#7A4D33")

BRONZE_DEEP = hex_rgba("#402B14")
BRONZE_DARK = hex_rgba("#644522")
BRONZE_MID = hex_rgba("#8F6735")
BRONZE_LIGHT = hex_rgba("#BD9252")
BRONZE_HILITE = hex_rgba("#DBB675")

BONE_DEEP = hex_rgba("#786852")
BONE_DARK = hex_rgba("#9E8B70")
BONE_MID = hex_rgba("#BEA98E")
BONE_LIGHT = hex_rgba("#D8C8AE")
BONE_HILITE = hex_rgba("#E4D8C3")

VOLCANIC_DEEP = hex_rgba("#181619")
VOLCANIC_DARK = hex_rgba("#242126")
VOLCANIC_MID = hex_rgba("#322E35")
VOLCANIC_EDGE = hex_rgba("#48424A")

EMBER_HALO = hex_rgba("#FF4D00")
EMBER_MID = hex_rgba("#FF7A1A")
EMBER_CORE = hex_rgba("#FFD89B")


# ---------------------------------------------------------------------------
# Crisp 1px Molten Ember Crack Painter
# ---------------------------------------------------------------------------

def draw_ember_cracks(
    base: Image.Image,
    glow: Image.Image,
    polylines: List[List[Tuple[int, int]]],
    box: Tuple[int, int, int, int],
    hot_nodes: List[Tuple[int, int]] | None = None,
    transparent_bg: bool = False,
    halo_strength: float = 0.34,
    halo_glow_alpha: int = 85,
) -> None:
    """Paint crisp 1px molten ember cracks with tight #FF6B1A halo & #FFB830/#FFF0CC core."""
    bx0, by0, bx1, by1 = box
    core_pts: set[Tuple[int, int]] = set()
    halo_pts: set[Tuple[int, int]] = set()

    for line in polylines:
        for i in range(len(line) - 1):
            x0, y0 = line[i]
            x1, y1 = line[i + 1]
            steps = max(abs(x1 - x0), abs(y1 - y0), 1)
            for s in range(steps + 1):
                t = s / steps
                px = int(round(x0 + (x1 - x0) * t))
                py = int(round(y0 + (y1 - y0) * t))
                if bx0 <= px < bx1 and by0 <= py < by1:
                    core_pts.add((px, py))
                    for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                        nx, ny = px + dx, py + dy
                        if bx0 <= nx < bx1 and by0 <= ny < by1:
                            halo_pts.add((nx, ny))

    halo_only = halo_pts - core_pts
    hot_set = set(hot_nodes or [])

    if not transparent_bg and halo_strength > 0.0:
        for px, py in sorted(halo_only):
            near_hot = any((px + dx, py + dy) in hot_set for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)))
            if not near_hot and ((px + py) % 2 != 0):
                continue
            strength = halo_strength if near_hot else halo_strength * 0.65
            g_alpha = halo_glow_alpha if near_hot else int(halo_glow_alpha * 0.60)
            cur = base.getpixel((px, py))
            set_px(base, px, py, lerp_rgb(cur, EMBER_HALO, strength))
            if g_alpha > 0:
                set_px(glow, px, py, (EMBER_HALO[0], EMBER_HALO[1], EMBER_HALO[2], g_alpha))

    for px, py in sorted(core_pts):
        is_hot = (px, py) in hot_set
        if transparent_bg:
            col = EMBER_CORE if is_hot else EMBER_MID
            set_px(base, px, py, col)
            set_px(glow, px, py, col)
        else:
            col = EMBER_CORE if is_hot else (EMBER_MID if (px + py) % 3 != 0 else EMBER_HALO)
            set_px(base, px, py, col)
            set_px(glow, px, py, col)


# ---------------------------------------------------------------------------
# Clean Directional 64x64 Texture & Glowmask Generator
# ---------------------------------------------------------------------------

def build_textures() -> Tuple[Image.Image, Image.Image]:
    base = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))
    glow = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))

    # ------------------------------------------------------------------
    # 1. VOLCANIC BASALT LIMB PLATE — WEST (-X): [0..16, 0..24]
    #    Dark charred volcanic rock inlay with clean directional bevels
    #    and fine 1px molten ember cracks.
    # ------------------------------------------------------------------
    for ly in range(24):
        for lx in range(16):
            u = lx / 15.0
            v = ly / 23.0
            # Clean directional facet shading (top-front lit, back/bottom darker)
            facet = (1.0 - u) * 0.42 + (1.0 - abs(v - 0.38)) * 0.30
            # Subtle angular volcanic strata wave (deterministic, zero noise)
            strata = math.sin(ly * 0.55 + lx * 0.35) * 0.08
            t = max(0.0, min(1.0, 0.16 + facet + strata))
            col = lerp_rgb(VOLCANIC_DEEP, VOLCANIC_MID, t)
            # Clean carved bevel edges
            if lx in (0, 15) or ly in (0, 23):
                col = lerp_rgb(col, VOLCANIC_EDGE if (lx == 0 or ly == 0) else VOLCANIC_DEEP, 0.58)
            elif lx == 1:
                col = lerp_rgb(col, VOLCANIC_EDGE, 0.25)
            set_px(base, lx, ly, col)

    # Fine 1px branching ember cracks on the volcanic plate (100% intense fire/ember)
    volcanic_cracks = [
        [(3, 21), (5, 17), (8, 13), (7, 9), (10, 5), (12, 2)],
        [(8, 13), (12, 11), (13, 9)],
        [(7, 9), (4, 7), (3, 5)],
        [(5, 17), (9, 18)],
    ]
    # Only 2 hottest junction pixels get #FFD89B
    volcanic_hot = [(8, 13), (7, 9)]
    draw_ember_cracks(
        base, glow, volcanic_cracks, (1, 1, 15, 23),
        hot_nodes=volcanic_hot, halo_strength=0.38, halo_glow_alpha=105,
    )

    # Mirror Volcanic Plate into EAST (+X): [16..32, 0..24]
    mirror_region_h(base, 0, 0, 16, 24, 16, 0)
    mirror_region_h(glow, 0, 0, 16, 24, 16, 0)

    # ------------------------------------------------------------------
    # 2. VOLCANIC SPINE / FRONT RIDGE (-Z): [32..40, 0..24]
    #    Clean dark volcanic bevel with a fine central 1px ember seam
    # ------------------------------------------------------------------
    for ly in range(24):
        for lx in range(8):
            cyl = [0.22, 0.45, 0.68, 0.80, 0.80, 0.65, 0.40, 0.18][lx]
            col = lerp_rgb(VOLCANIC_DEEP, VOLCANIC_EDGE, cyl * 0.72)
            if ly in (0, 23):
                col = lerp_rgb(col, VOLCANIC_DEEP, 0.45)
            set_px(base, 32 + lx, ly, col)

    spine_cracks = [
        [(35, 22), (36, 17), (35, 12), (36, 7), (35, 2)],
    ]
    draw_ember_cracks(
        base, glow, spine_cracks, (33, 1, 39, 23),
        hot_nodes=[(35, 12)],
        halo_strength=0.34, halo_glow_alpha=85,
    )

    # ------------------------------------------------------------------
    # 3. CARVED DARK RECURVE WOOD: [40..52, 0..24]
    #    Clean directional bevel + smooth longitudinal wood grain (#3B2618 .. #5C3A21)
    # ------------------------------------------------------------------
    for ly in range(24):
        for lx in range(12):
            # Two clean 6px face strips (0..5 side wood, 6..11 front/back bevel wood)
            local_x = lx % 6
            bevel = [0.16, 0.56, 0.86, 0.76, 0.46, 0.14][local_x]
            # Smooth continuous wood grain bands (zero mottled noise)
            grain = math.sin(ly * 0.42 + local_x * 1.15) * 0.12 + math.cos(ly * 0.21) * 0.06
            # Subtle vertical darkening near ends for natural AO
            end_ao = -0.14 if ly in (0, 1, 22, 23) else 0.0
            t = max(0.0, min(1.0, bevel + grain + end_ao))
            col = lerp_rgb(WOOD_DEEP, WOOD_HILITE, t * 0.85)
            # Crisp carved groove line down the middle of the limb side
            if local_x == 3 and 2 <= ly <= 21 and lx < 6:
                col = lerp_rgb(col, WOOD_DARK, 0.35)
            set_px(base, 40 + lx, ly, col)

    # ------------------------------------------------------------------
    # 4. AGED IVORY BONE TIPS & FANGS: [52..64, 0..24]
    #    Aged ivory (#D8C8AE) with deeper warm-brown root shading (#9E8B70 / #786852)
    # ------------------------------------------------------------------
    for ly in range(24):
        for lx in range(12):
            local_x = lx % 6
            v = ly / 23.0  # 0 = ivory tip, 1 = aged shaded base
            cyl = [0.22, 0.58, 0.88, 0.78, 0.46, 0.18][local_x]
            # Stronger warm aged shading near base (v -> 1) to blend with dark wood
            base_grad = (1.0 - v) * 0.48
            ridge = -0.07 if (ly % 6 == 0 and ly > 3) else 0.0
            t = max(0.0, min(1.0, cyl * 0.52 + base_grad + ridge))
            col = lerp_rgb(BONE_DARK, BONE_LIGHT, t)
            if v > 0.65:
                col = lerp_rgb(col, BONE_DEEP, (v - 0.65) / 0.35 * 0.65)
            elif v < 0.20 and local_x in (2, 3):
                col = lerp_rgb(col, BONE_HILITE, 0.35)
            set_px(base, 52 + lx, ly, col)

    # ------------------------------------------------------------------
    # 5. WRAPPED DARK LEATHER GRIP: [0..16, 24..40]
    #    Clean diagonal overlapping leather straps with crisp folded creases
    # ------------------------------------------------------------------
    for ly in range(16):
        for lx in range(16):
            local_x = lx % 8
            cyl = [0.18, 0.48, 0.78, 0.90, 0.80, 0.58, 0.34, 0.16][local_x]
            # Crisp diagonal wrap pitch (every 4px)
            diag = (ly * 2 + local_x) % 6
            if diag == 0:
                col = LEATHER_DEEP
            elif diag == 1:
                col = lerp_rgb(LEATHER_MID, LEATHER_LIGHT, cyl)
            elif diag == 5:
                col = lerp_rgb(LEATHER_DEEP, LEATHER_DARK, cyl)
            else:
                col = lerp_rgb(LEATHER_DARK, LEATHER_LIGHT, cyl * 0.82)
            # Subtle clean cross-stitching at center seam
            if local_x in (3, 4) and diag == 2 and (ly % 2 == 0):
                col = lerp_rgb(col, LEATHER_SEAM, 0.45)
            set_px(base, lx, 24 + ly, col)

    # ------------------------------------------------------------------
    # 6. AGED BRONZE COLLARS, LASHINGS & ARROW REST: [16..32, 24..40]
    #    [16..24, 24..40]: Brushed bronze collar bands with chamfered rims
    #    [24..32, 24..40]: Darkened leather+bronze lashing wraps (siyah collar)
    # ------------------------------------------------------------------
    for ly in range(16):
        for lx in range(8):
            cyl = [0.20, 0.55, 0.92, 0.85, 0.62, 0.40, 0.25, 0.15][lx]
            if ly in (0, 15):
                col = lerp_rgb(BRONZE_DEEP, BRONZE_MID, cyl)
            elif ly in (1, 2, 13, 14):
                col = lerp_rgb(BRONZE_MID, BRONZE_HILITE, cyl)
            elif ly in (7, 8):
                # Engraved dark recessed center groove
                col = lerp_rgb(BRONZE_DEEP, BRONZE_DARK, cyl)
            else:
                col = lerp_rgb(BRONZE_DARK, BRONZE_LIGHT, cyl)
            set_px(base, 16 + lx, 24 + ly, col)

    for ly in range(16):
        for lx in range(8):
            cyl = [0.22, 0.58, 0.86, 0.78, 0.55, 0.38, 0.24, 0.16][lx]
            # Alternating bronze & dark leather lashing bands
            if ly in (0, 1, 6, 7, 14, 15):
                col = lerp_rgb(BRONZE_DARK, BRONZE_HILITE, cyl * 0.85)
            elif ly in (2, 8, 13):
                col = LEATHER_DEEP
            else:
                col = lerp_rgb(LEATHER_DARK, LEATHER_LIGHT, cyl * 0.75)
            set_px(base, 24 + lx, 24 + ly, col)

    # ------------------------------------------------------------------
    # 7. END CAPS (WOOD / LEATHER / BRONZE): [32..44, 24..40]
    # ------------------------------------------------------------------
    for ly in range(16):
        for lx in range(12):
            bx = lx % 4
            border = bx in (0, 3) or ly in (0, 15)
            if lx < 4:
                col = WOOD_DARK if border else WOOD_LIGHT
            elif lx < 8:
                col = LEATHER_DEEP if border else LEATHER_MID
            else:
                col = BRONZE_DARK if border else BRONZE_LIGHT
            set_px(base, 32 + lx, 24 + ly, col)

    # ------------------------------------------------------------------
    # 8. INCANDESCENT BOWSTRING & EMBER NOCK: [44..56, 24..40]
    #    100% fiery ember orange (#FF4D00 / #FF7A1A) with tiny #FFD89B center spark
    # ------------------------------------------------------------------
    for ly in range(16):
        pulse = 0.5 + 0.5 * math.sin(ly * math.pi / 7.5)
        for lx in range(6):
            if lx in (2, 3):
                col = lerp_rgb(EMBER_HALO, EMBER_MID, 0.72 + 0.28 * pulse)
                gcol = col
            elif lx in (1, 4):
                col = lerp_rgb(EMBER_HALO, EMBER_MID, 0.45)
                gcol = col
            else:
                col = EMBER_HALO
                gcol = (EMBER_HALO[0], EMBER_HALO[1], EMBER_HALO[2], 215)
            set_px(base, 44 + lx, 24 + ly, col)
            set_px(glow, 44 + lx, 24 + ly, gcol)

    for ly in range(16):
        for lx in range(6):
            on_rim = lx in (0, 5) or ly in (0, 1, 14, 15)
            if on_rim:
                set_px(base, 50 + lx, 24 + ly, BRONZE_DARK)
            else:
                # Only 2 central pixels at nock serving get #FFD89B hot core
                hot = (lx == 2 and ly in (7, 8))
                col = EMBER_CORE if hot else (EMBER_MID if lx in (2, 3) else EMBER_HALO)
                set_px(base, 50 + lx, 24 + ly, col)
                set_px(glow, 50 + lx, 24 + ly, col)

    # ------------------------------------------------------------------
    # 9. VOLCANIC CAP & BRONZE RIVET STUDS: [56..64, 24..40]
    # ------------------------------------------------------------------
    for ly in range(16):
        for lx in range(8):
            if ly < 8:
                border = lx in (0, 7) or ly in (0, 7)
                col = VOLCANIC_DEEP if border else VOLCANIC_MID
            else:
                d = math.hypot(lx - 3.5, (ly - 8) - 3.5) / 4.2
                col = lerp_rgb(BRONZE_HILITE, BRONZE_DEEP, min(1.0, d))
            set_px(base, 56 + lx, 24 + ly, col)

    # ------------------------------------------------------------------
    # 10. 3D EMISSIVE EMBER SPARK CARDS (100% TRANSPARENT BG): Y = 40..56
    #     Card 1: [0..16, 40..56]  — Rising curving ember sparks near upper string
    #     Card 2: [16..32, 40..56] — Drifting sparks near volcanic mid-limb
    #     Card 3: [32..48, 40..56] — Fine floating ember motes near lower string
    #     [48..64, 40..64] remains 100% transparent for 0.06 edge UV mapping!
    # ------------------------------------------------------------------
    def paint_ember_specks(specks: List[Tuple[int, int, RGBA, RGBA]]) -> None:
        for sx, sy, bcol, gcol in specks:
            set_px(base, sx, sy, bcol)
            set_px(glow, sx, sy, gcol)

    # Card 1: organic asymmetric ember specks for upper volcanic cracks
    paint_ember_specks([
        (5, 44, EMBER_MID, EMBER_MID),
        (6, 44, EMBER_CORE, EMBER_CORE),
        (11, 48, EMBER_HALO, (EMBER_HALO[0], EMBER_HALO[1], EMBER_HALO[2], 210)),
        (4, 52, EMBER_MID, EMBER_MID),
    ])

    # Card 2: organic asymmetric ember specks for lower volcanic cracks
    paint_ember_specks([
        (21, 43, EMBER_HALO, (EMBER_HALO[0], EMBER_HALO[1], EMBER_HALO[2], 215)),
        (26, 47, EMBER_CORE, EMBER_CORE),
        (27, 48, EMBER_MID, EMBER_MID),
        (20, 52, EMBER_MID, EMBER_MID),
    ])

    # Card 3: tiny drifting cinder motes
    paint_ember_specks([
        (38, 45, EMBER_MID, EMBER_MID),
        (43, 50, EMBER_HALO, (EMBER_HALO[0], EMBER_HALO[1], EMBER_HALO[2], 200)),
        (36, 52, EMBER_MID, EMBER_MID),
    ])

    return base, glow


# ---------------------------------------------------------------------------
# Geometry Helpers (Strict Per-Face UV & ZERO Z-Fighting)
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


def mirror_cube_y(cube: Dict, y_mid: float = 8.0) -> Dict:
    """Mirror a cube symmetrically across y = y_mid (inverting Y origin and X/Z rotations)."""
    ox, oy, oz = cube["origin"]
    sx, sy, sz = cube["size"]
    new_oy = round(2.0 * y_mid - (oy + sy), 4)
    mirrored = {
        "origin": [ox, new_oy, oz],
        "size": [sx, sy, sz],
        "uv": dict(cube["uv"]),
    }
    if "pivot" in cube:
        px, py, pz = cube["pivot"]
        mirrored["pivot"] = [px, round(2.0 * y_mid - py, 4), pz]
    if "rotation" in cube:
        rx, ry, rz = cube["rotation"]
        mirrored["rotation"] = [round(-rx, 4), ry, round(-rz, 4)]
    return mirrored


def uniform_faces(
    side: Tuple[int, int, int, int],
    cap: Tuple[int, int, int, int],
    alt_side: Tuple[int, int, int, int] | None = None,
) -> Dict[str, Tuple[int, int, int, int]]:
    s2 = alt_side or side
    return {
        "north": s2,
        "south": s2,
        "west": side,
        "east": side,
        "up": cap,
        "down": cap,
    }


def volcanic_plate_uv(v0: int, vh: int) -> Dict[str, Tuple[int, int, int, int]]:
    cap = (56, 24, 8, 8)
    return {
        "west": (0, v0, 16, vh),
        "east": (16, v0, 16, vh),
        "north": (32, v0, 8, vh),
        "south": cap,
        "up": cap,
        "down": cap,
    }


def spark_uv(card_x: int) -> Dict[str, Tuple[int, int, int, int]]:
    trans = (56, 56, 4, 4)
    return {
        "west": (card_x, 40, 16, 16),
        "east": (card_x, 40, 16, 16),
        "north": trans,
        "south": trans,
        "up": trans,
        "down": trans,
    }


# ---------------------------------------------------------------------------
# Build Full AAA Articulated Recurve Bow Geometry (48 cubes, ZERO Z-fighting)
# ---------------------------------------------------------------------------

def build_geometry() -> Dict:
    root_cubes: List[Dict] = []
    upper_cubes: List[Dict] = []
    string_top_cubes: List[Dict] = []
    string_bot_cubes: List[Dict] = []
    spark_cubes: List[Dict] = []

    # Shared UV maps
    wood_uv = uniform_faces((40, 0, 6, 24), (32, 24, 4, 16), (46, 0, 6, 24))
    wood_short_uv = uniform_faces((40, 4, 6, 16), (32, 24, 4, 16), (46, 4, 6, 16))
    bone_uv = uniform_faces((52, 0, 6, 24), (58, 0, 6, 8), (58, 0, 6, 24))
    bone_fang_uv = uniform_faces((52, 0, 6, 18), (58, 0, 6, 6), (58, 0, 6, 18))
    leather_uv = uniform_faces((0, 24, 8, 16), (36, 24, 4, 16), (8, 24, 8, 16))
    bronze_uv = uniform_faces((16, 24, 8, 16), (40, 24, 4, 16))
    lashing_uv = uniform_faces((24, 24, 8, 16), (40, 24, 4, 16))
    rivet_uv = uniform_faces((56, 32, 8, 8), (56, 32, 8, 8))
    string_uv = uniform_faces((44, 24, 6, 16), (45, 24, 4, 4))
    nock_uv = uniform_faces((50, 24, 6, 16), (40, 24, 4, 16))

    # ==================================================================
    # BONE 1: bow_root (Central Ergonomic Grip, Bronze Collars & Arrow Rest)
    # Pivot at [0, 8.0, -1.1] (hand center); generous ~3.0px brace height to string at z=+2.35!
    # Strict X-thickness hierarchy:
    #   Palm Swell: 1.32 | Grip Core: 1.48 | Leather Bolsters: 1.62
    #   Inner Trim Rings: 1.74 | Bronze Collars: 1.88 | Side Rivets: 2.04
    # ==================================================================
    # 1. Main leather-wrapped grip core (X = 1.48, z = -1.92..-0.36)
    root_cubes.append(make_cube(*centered_x(1.48, 5.75, -1.92, 4.50, 1.56), leather_uv))
    # 2. Contoured front wood palm swell (X = 1.32, z = -2.42..-1.76)
    root_cubes.append(make_cube(*centered_x(1.32, 6.20, -2.42, 3.60, 0.66), wood_short_uv))
    # 3-4. Raised ergonomic leather grip bolsters (X = 1.62)
    root_cubes.append(make_cube(*centered_x(1.62, 8.35, -2.00, 1.25, 1.72), leather_uv))
    root_cubes.append(make_cube(*centered_x(1.62, 6.40, -2.00, 1.25, 1.72), leather_uv))
    # 5-6. Inner bronze accent trim rings flanking grip wraps (X = 1.74)
    root_cubes.append(make_cube(*centered_x(1.74, 9.74, -2.08, 0.42, 1.86), bronze_uv))
    root_cubes.append(make_cube(*centered_x(1.74, 5.84, -2.08, 0.42, 1.86), bronze_uv))
    # 7-8. Sculpted angled bronze chevron riser collars (X = 1.88, matching sheet.jpg)
    root_cubes.append(make_cube(
        *centered_x(1.88, 10.08, -2.28, 0.84, 2.08),
        bronze_uv,
        pivot=(0.0, 10.50, -1.24),
        rotation=(16.0, 0.0, 0.0),
    ))
    root_cubes.append(make_cube(
        *centered_x(1.88, 5.08, -2.28, 0.84, 2.08),
        bronze_uv,
        pivot=(0.0, 5.50, -1.24),
        rotation=(-16.0, 0.0, 0.0),
    ))
    # 9-10. Compact carved bone riser guards inset on front (-Z) above/below grip (X = 1.44)
    root_cubes.append(make_cube(
        *centered_x(1.44, 9.88, -2.86, 0.90, 0.86),
        bone_fang_uv,
        pivot=(0.0, 10.30, -2.40),
        rotation=(22.0, 0.0, 0.0),
    ))
    root_cubes.append(make_cube(
        *centered_x(1.44, 5.22, -2.86, 0.90, 0.86),
        bone_fang_uv,
        pivot=(0.0, 5.70, -2.40),
        rotation=(-22.0, 0.0, 0.0),
    ))
    # 11-12. Lateral bronze collar rivets (X = 2.04)
    root_cubes.append(make_cube(*centered_x(2.04, 10.34, -1.42, 0.34, 0.34), rivet_uv))
    root_cubes.append(make_cube(*centered_x(2.04, 5.32, -1.42, 0.34, 0.34), rivet_uv))
    # 13. Side bronze arrow-rest shelf on right (+X) cheek above grip
    root_cubes.append(make_cube((0.72, 9.48, -2.32), (0.48, 0.34, 1.15), bronze_uv))

    # ==================================================================
    # BONE 2: upper_limb (parent: bow_root, pivot: [0, 10.6, -1.55])
    # Graceful S-curve recurve limb matching sheet.jpg & render.jpg:
    #   Riser (-1.2) -> Forward Belly (-3.7) -> Deep Swept Arch (+1.7) -> Forward Recurve Ivory Tip (+0.4)
    # ==================================================================
    # 14. Riser fadeout limb root sweeping forward (-Z) (X = 1.50)
    upper_cubes.append(make_cube(
        *centered_x(1.50, 10.48, -2.45, 2.55, 1.62),
        wood_uv,
        pivot=(0.0, 10.60, -1.65),
        rotation=(26.0, 0.0, 0.0),
    ))
    # 15-16. Sleek welded aged-ivory curved fang jutting forward-upward from riser fadeout
    upper_cubes.append(make_cube(
        *centered_x(0.60, 10.90, -3.88, 0.58, 1.55),
        bone_fang_uv,
        pivot=(0.0, 11.19, -2.35),
        rotation=(-14.0, 0.0, 0.0),
    ))
    upper_cubes.append(make_cube(
        *centered_x(0.38, 11.34, -4.86, 0.36, 1.16),
        bone_fang_uv,
        pivot=(0.0, 11.52, -3.72),
        rotation=(-34.0, 0.0, 0.0),
    ))
    # 17. Mid-limb carved dark wood core sweeping to forward belly apex (X = 1.36)
    upper_cubes.append(make_cube(
        *centered_x(1.36, 12.40, -3.52, 3.65, 1.56),
        wood_uv,
        pivot=(0.0, 12.60, -2.75),
        rotation=(6.0, 0.0, 0.0),
    ))
    # 18-19. Inlaid dark volcanic rock plates with crisp 1px glowing ember cracks (X = 1.54 & 1.46)
    upper_cubes.append(make_cube(
        *centered_x(1.54, 12.15, -3.60, 2.35, 1.44),
        volcanic_plate_uv(11, 13),
        pivot=(0.0, 12.30, -2.88),
        rotation=(12.0, 0.0, 0.0),
    ))
    upper_cubes.append(make_cube(
        *centered_x(1.46, 14.20, -3.82, 2.15, 1.36),
        volcanic_plate_uv(0, 12),
        pivot=(0.0, 14.35, -3.14),
        rotation=(-14.0, 0.0, 0.0),
    ))
    # 20. Upper wood limb sweeping gracefully far back (+Z) toward string nock (X = 1.22)
    upper_cubes.append(make_cube(
        *centered_x(1.22, 15.65, -3.32, 4.35, 1.38),
        wood_uv,
        pivot=(0.0, 15.85, -2.65),
        rotation=(-40.0, 0.0, 0.0),
    ))
    # 21. Slender beveled front wood spine along upper arch (X = 0.84)
    upper_cubes.append(make_cube(
        *centered_x(0.84, 16.05, -3.68, 3.55, 0.70),
        wood_short_uv,
        pivot=(0.0, 16.25, -3.00),
        rotation=(-40.0, 0.0, 0.0),
    ))
    # 22. Leather & aged bronze recurve lashing wrap at string nock collar (X = 1.32)
    upper_cubes.append(make_cube(
        *centered_x(1.32, 18.65, 0.12, 0.84, 1.44),
        lashing_uv,
        pivot=(0.0, 19.05, 0.85),
        rotation=(-34.0, 0.0, 0.0),
    ))
    # 23. Small forged bronze bowstring nock saddle on +Z side (X = 0.78)
    upper_cubes.append(make_cube(
        *centered_x(0.78, 18.88, 1.25, 0.56, 0.78),
        bronze_uv,
        pivot=(0.0, 19.16, 1.55),
        rotation=(-20.0, 0.0, 0.0),
    ))
    # 24. Recurve wooden siyah lever flicking cleanly forward (-Z) (X = 1.06)
    upper_cubes.append(make_cube(
        *centered_x(1.06, 19.12, 0.55, 1.55, 1.12),
        wood_short_uv,
        pivot=(0.0, 19.28, 1.10),
        rotation=(18.0, 0.0, 0.0),
    ))
    # 25-26. Sculpted ivory/bone recurve horn tip flicking forward (-Z) (X = 0.90 -> 0.66)
    upper_cubes.append(make_cube(
        *centered_x(0.90, 20.38, 0.08, 1.15, 0.94),
        bone_uv,
        pivot=(0.0, 20.52, 0.55),
        rotation=(32.0, 0.0, 0.0),
    ))
    upper_cubes.append(make_cube(
        *centered_x(0.66, 21.18, -0.48, 0.88, 0.74),
        bone_uv,
        pivot=(0.0, 21.30, -0.10),
        rotation=(44.0, 0.0, 0.0),
    ))

    # ==================================================================
    # BONE 3: lower_limb (parent: bow_root, pivot: [0, 5.4, -1.55])
    # Exact symmetrical mirror of upper_limb across y = 8.0!
    # ==================================================================
    lower_cubes = [mirror_cube_y(c, y_mid=8.0) for c in upper_cubes]

    # ==================================================================
    # BONES 4 & 5: bowstring_top & bowstring_bottom (Stylized Hot Filament ~0.18-0.28px)
    # Upper nock anchor: [0, 19.18, 1.92] | Lower nock anchor: [0, -3.18, 1.92]
    # Center nocking point: [0, 8.00, 1.92] -> crisp air gap behind leather grip!
    # ==================================================================
    # 40. Upper glowing bowstring filament (X = 0.16, Z = 0.16, Y = 8.00..19.18)
    string_top_cubes.append(make_cube((-0.08, 8.00, 1.84), (0.16, 11.18, 0.16), string_uv))
    # 41. Center hot ember nocking serving bead (X = 0.28, Z = 0.28, Y = 7.75..8.25)
    string_top_cubes.append(make_cube((-0.14, 7.75, 1.78), (0.28, 0.50, 0.28), nock_uv))

    # 42. Lower glowing bowstring filament (X = 0.14, Z = 0.14, Y = -3.18..8.00 — distinct X avoids overlap!)
    string_bot_cubes.append(make_cube((-0.07, -3.18, 1.85), (0.14, 11.18, 0.14), string_uv))

    # ==================================================================
    # BONE 6: ember_sparks (4 Tiny Asymmetric Embers near Volcanic Cracks)
    # Thickness = 0.06, strictly organic & asymmetric around upper/lower volcanic plates!
    # ==================================================================
    # 43. Upper volcanic crack — left-outer drifting ember
    spark_cubes.append(make_cube(
        (-0.98, 12.80, -4.95),
        (0.06, 2.70, 2.00),
        spark_uv(0),
        pivot=(-0.95, 14.15, -3.95),
        rotation=(11.0, -24.0, -7.0),
    ))
    # 44. Upper volcanic crack — higher right-inner rising cinder
    spark_cubes.append(make_cube(
        (0.86, 14.40, -4.45),
        (0.06, 2.40, 1.85),
        spark_uv(32),
        pivot=(0.89, 15.60, -3.52),
        rotation=(-14.0, 19.0, 9.0),
    ))
    # 45. Lower volcanic crack — right-outer drifting ember (staggered height)
    spark_cubes.append(make_cube(
        (0.94, 0.45, -4.85),
        (0.06, 2.65, 1.95),
        spark_uv(16),
        pivot=(0.97, 1.78, -3.88),
        rotation=(-9.0, 26.0, 6.0),
    ))
    # 46. Lower volcanic crack — lower left-inner cinder mote
    spark_cubes.append(make_cube(
        (-0.88, -0.75, -4.15),
        (0.06, 2.35, 1.80),
        spark_uv(32),
        pivot=(-0.85, 0.42, -3.25),
        rotation=(15.0, -17.0, -8.0),
    ))

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.ember_recurve_bow",
                    "texture_width": TEX_W,
                    "texture_height": TEX_H,
                    "visible_bounds_width": 3.0,
                    "visible_bounds_height": 3.0,
                    "visible_bounds_offset": [0, 0.5, 0],
                },
                "bones": [
                    {
                        "name": "bow_root",
                        "pivot": [0, 8.0, -1.1],
                        "cubes": root_cubes,
                    },
                    {
                        "name": "upper_limb",
                        "parent": "bow_root",
                        "pivot": [0, 10.6, -1.55],
                        "cubes": upper_cubes,
                    },
                    {
                        "name": "lower_limb",
                        "parent": "bow_root",
                        "pivot": [0, 5.4, -1.55],
                        "cubes": lower_cubes,
                    },
                    {
                        "name": "bowstring_top",
                        "parent": "bow_root",
                        "pivot": [0, 19.18, 1.92],
                        "cubes": string_top_cubes,
                    },
                    {
                        "name": "bowstring_bottom",
                        "parent": "bow_root",
                        "pivot": [0, -3.18, 1.92],
                        "cubes": string_bot_cubes,
                    },
                    {
                        "name": "ember_sparks",
                        "parent": "bow_root",
                        "pivot": [0, 8.0, 0],
                        "cubes": spark_cubes,
                    },
                ],
            }
        ],
    }
    return geo


def preserve_16x16_icon() -> None:
    """Preserve the existing 16x16 GUI icon verbatim as ember_recurve_bow_icon.png before writing 64x64 3D texture."""
    if not ICON_BACKUP.exists() and TEX_OUT.exists():
        with Image.open(TEX_OUT) as img:
            if img.size == (16, 16):
                shutil.copy2(TEX_OUT, ICON_BACKUP)
                print(f"Preserved 16x16 icon verbatim -> {ICON_BACKUP}")


def main() -> None:
    GEO_OUT.parent.mkdir(parents=True, exist_ok=True)
    TEX_OUT.parent.mkdir(parents=True, exist_ok=True)

    preserve_16x16_icon()

    base_img, glow_img = build_textures()
    geo = build_geometry()

    GEO_OUT.write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")
    base_img.save(TEX_OUT)
    glow_img.save(GLOW_OUT)

    bones = geo["minecraft:geometry"][0]["bones"]
    total_cubes = sum(len(b["cubes"]) for b in bones)
    glow_pixels = sum(1 for a in glow_img.tobytes()[3::4] if a > 0)
    bone_summary = ", ".join(f"{b['name']}={len(b['cubes'])}" for b in bones)
    print("Generated Ember Recurve Bow AAA assets successfully:")
    print(f"  Total cubes : {total_cubes} ({bone_summary})")
    print(f"  Glow pixels : {glow_pixels} / {TEX_W * TEX_H}")
    print(f"  Geometry    : {GEO_OUT}")
    print(f"  Texture     : {TEX_OUT} ({base_img.size[0]}x{base_img.size[1]})")
    print(f"  Glowmask    : {GLOW_OUT} ({glow_img.size[0]}x{glow_img.size[1]})")


if __name__ == "__main__":
    main()
