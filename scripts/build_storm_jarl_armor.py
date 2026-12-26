#!/usr/bin/env python3
"""
build_storm_jarl_armor.py - Epic AAA 3D GeckoLib 4.8.5 armor generator for
Set 2: Armadura del Jarl de la Tormenta (Storm Jarl Armor).

Generates:
  - src/main/resources/assets/elemental_regalia/geo/armor/storm_jarl_armor.geo.json
  - src/main/resources/assets/elemental_regalia/textures/armor/storm_jarl_armor.png (128x128)
  - src/main/resources/assets/elemental_regalia/textures/armor/storm_jarl_armor_glowmask.png (128x128)
  - src/main/resources/assets/elemental_regalia/animations/armor/storm_jarl_armor.animation.json
"""

from __future__ import annotations

import json
import math
import random
from pathlib import Path
from typing import Any, List, Tuple

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "elemental_regalia"
GEO_OUT = ASSETS / "geo" / "armor" / "storm_jarl_armor.geo.json"
TEX_OUT = ASSETS / "textures" / "armor" / "storm_jarl_armor.png"
GLOW_OUT = ASSETS / "textures" / "armor" / "storm_jarl_armor_glowmask.png"
ANIM_OUT = ASSETS / "animations" / "armor" / "storm_jarl_armor.animation.json"

TEX_W = 128
TEX_H = 128

RGBA = Tuple[int, int, int, int]


# ---------------------------------------------------------------------------
# Color Helpers (coherent with build_thunderfang_axe.py)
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


# ---------------------------------------------------------------------------
# Clean AAA Palette (Dark Forged Steel — Zero Cobblestone Noise)
# ---------------------------------------------------------------------------
# Dark forged steel (#191D23 to #3B4250 with crisp bevels)
STEEL_DEEP  = hex_rgba("#191D23")
STEEL_DARK  = hex_rgba("#242830")
STEEL_MID   = hex_rgba("#2F3540")
STEEL_LIGHT = hex_rgba("#3B4250")
STEEL_BEVEL = hex_rgba("#525C6E")
STEEL_SPEC  = hex_rgba("#768296")

# Sober aged bronze (#4A3416 / #6E4E23 / #9E7334 — restrained royal accents)
BRONZE_DEEP  = hex_rgba("#4A3416")
BRONZE_DARK  = hex_rgba("#6E4E23")
BRONZE_MID   = hex_rgba("#86602B")
BRONZE_LIGHT = hex_rgba("#9E7334")
BRONZE_EDGE  = hex_rgba("#BA8D4A")

# Dark forged leather (identical to Thunderfang Axe)
LEATHER_DEEP   = hex_rgba("#2A160B")
LEATHER_DARK   = hex_rgba("#442414")
LEATHER_MID    = hex_rgba("#633720")
LEATHER_LIGHT  = hex_rgba("#824C2F")
LEATHER_STITCH = hex_rgba("#9E6844")

# Dark charcoal wolf fur (#181A1F to #4A4F5A, organic irregular tufts)
FUR_DEEP  = hex_rgba("#181A1F")
FUR_DARK  = hex_rgba("#22252B")
FUR_MID   = hex_rgba("#32363F")
FUR_LIGHT = hex_rgba("#4A4F5A")
FUR_SOFT  = hex_rgba("#585E6B")

# Solid dark blue-charcoal cloak fabric (#1B2230)
CLOAK_DEEP  = hex_rgba("#111620")
CLOAK_DARK  = hex_rgba("#161C28")
CLOAK_MID   = hex_rgba("#1B2230")
CLOAK_LIGHT = hex_rgba("#242D3E")
CLOAK_TRIM  = hex_rgba("#2B3548")

# Clean bone/ivory horns (#D6C8B0 darkening smoothly to #3A322B)
HORN_IVORY = hex_rgba("#D6C8B0")
HORN_BONE  = hex_rgba("#B3A289")
HORN_TAUPE = hex_rgba("#837360")
HORN_DARK  = hex_rgba("#594E43")
HORN_TIP   = hex_rgba("#3A322B")

# Understated dark forged chainmail
MAIL_VOID  = hex_rgba("#181C22")
MAIL_DARK  = hex_rgba("#252A33")
MAIL_MID   = hex_rgba("#3A414E")
MAIL_LIGHT = hex_rgba("#525B6B")

# Emissive 1px lightning/rune palette (exact match with Thunderfang Axe)
AMBER_HALO = hex_rgba("#D97706")
GOLD_CRACK = hex_rgba("#FFD166")
CORE_WHITE = hex_rgba("#FFF6CC")


# ---------------------------------------------------------------------------
# Clean Procedural Pixel-Art Canvas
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

    def paint_lightning_network(
        self,
        polylines: List[List[Tuple[int, int]]],
        box: Tuple[int, int, int, int],
        hot_nodes: List[Tuple[int, int]] | None = None,
        *,
        transparent_bg: bool = False,
        halo_strength: float = 0.18,
        halo_glow_alpha: int = 28,
        tight_halo: bool = True,
    ) -> None:
        """
        Exact 1px rune/lightning style from build_thunderfang_axe.py:
        minimal contained #D97706 halo + crisp 1px #FFD166 / #FFF6CC core.
        """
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

        # 1. Minimal contained amber halo (only on solid armor surfaces; 3D sparks stay razor crisp)
        if not transparent_bg and halo_strength > 0.0:
            for px, py in halo_only:
                if tight_halo:
                    near_hot = any(
                        (px + dx, py + dy) in hot_set
                        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1))
                    )
                    if not near_hot and ((px + py) % 2 != 0):
                        continue
                    strength = halo_strength if near_hot else halo_strength * 0.55
                    g_alpha = halo_glow_alpha if near_hot else int(halo_glow_alpha * 0.50)
                else:
                    strength = halo_strength
                    g_alpha = halo_glow_alpha
                cur = self.bp[px, py]
                self.px(px, py, lerp_rgb(cur, AMBER_HALO, strength))
                if g_alpha > 0:
                    self.gpx(px, py, (AMBER_HALO[0], AMBER_HALO[1], AMBER_HALO[2], g_alpha))

        # 2. Razor-sharp 1px #FFD166 vein + warm-white #FFF6CC hot nodes
        for px, py in sorted(core_pts):
            is_hot = (px, py) in hot_set
            if transparent_bg:
                col = CORE_WHITE if is_hot else GOLD_CRACK
                self.px(px, py, col)
                self.gpx(px, py, col)
            else:
                self.px(px, py, lerp_rgb(GOLD_CRACK, CORE_WHITE, 0.68 if is_hot else 0.14))
                self.gpx(px, py, CORE_WHITE if is_hot else GOLD_CRACK)

    def fill_steel_clean(
        self,
        u: int,
        v: int,
        w: int,
        h: int,
        *,
        top_bronze: bool = False,
        bottom_bronze: bool = False,
        border_bronze: bool = False,
        rivets: bool = False,
        center_ridge: bool = False,
        cylindrical: bool = False,
    ) -> None:
        """
        Clean directional dark forged steel (#242830 to #3B4250) with crisp bevels.
        ZERO mottled/cobblestone noise.
        """
        for dy in range(h):
            v_norm = dy / max(1, h - 1)
            for dx in range(w):
                u_norm = dx / max(1, w - 1)
                x, y = u + dx, v + dy

                is_top = dy == 0
                is_bot = dy == h - 1
                is_left = dx == 0
                is_right = dx == w - 1

                if border_bronze and (is_top or is_bot or is_left or is_right):
                    if is_top:
                        c = BRONZE_EDGE if not is_right else BRONZE_MID
                    elif is_bot:
                        c = BRONZE_DEEP
                    elif is_left:
                        c = BRONZE_LIGHT
                    else:
                        c = BRONZE_DARK
                    self.px(x, y, c)
                    continue

                if top_bronze and h >= 5 and dy <= 1:
                    if dy == 0:
                        c = BRONZE_EDGE if (w >= 4 and 1 <= dx <= w - 2) else BRONZE_MID
                    else:
                        c = BRONZE_DARK if not is_right else BRONZE_DEEP
                    self.px(x, y, c)
                    continue

                if top_bronze and h >= 5 and dy == 2:
                    self.px(x, y, STEEL_DEEP)
                    continue

                if bottom_bronze and h >= 5 and dy == h - 1:
                    c = BRONZE_MID if (1 <= dx <= w - 2) else BRONZE_DEEP
                    self.px(x, y, c)
                    continue

                if is_top and h >= 3:
                    c = STEEL_BEVEL if not is_right else STEEL_MID
                elif is_bot and h >= 3:
                    c = STEEL_DEEP
                elif is_left and w >= 3:
                    c = lerp_rgb(STEEL_LIGHT, STEEL_BEVEL, 0.35 * (1.0 - v_norm))
                elif is_right and w >= 3:
                    c = STEEL_DEEP
                else:
                    if cylindrical:
                        cyl = max(0.0, 1.0 - abs(u_norm - 0.35) * 1.65)
                        t = 0.18 + 0.55 * cyl + 0.25 * (1.0 - v_norm)
                    else:
                        diag = math.exp(-((u_norm * 0.8 + v_norm * 0.6 - 0.45) ** 2) / 0.12)
                        t = 0.12 + 0.55 * (1.0 - v_norm) + 0.28 * diag
                    c = lerp_rgb(STEEL_DARK, STEEL_LIGHT, t)
                self.px(x, y, c)

        if center_ridge and w >= 6 and h >= 4:
            mid_l = w // 2 - 1
            mid_r = w // 2
            y0 = 3 if top_bronze else (2 if border_bronze else 1)
            for dy in range(y0, h - 1):
                self.px(u + mid_l, v + dy, STEEL_DEEP)
                self.px(u + mid_r, v + dy, STEEL_BEVEL)

        if rivets and w >= 6 and h >= 5:
            inset_x = 1 if not border_bronze else 2
            top_y = 3 if top_bronze else (2 if border_bronze else 1)
            bot_y = h - 2 if not (border_bronze or bottom_bronze) else h - 3
            pts = [
                (u + inset_x, v + top_y),
                (u + w - 1 - inset_x, v + top_y),
            ]
            if bot_y > top_y + 1:
                pts.extend([
                    (u + inset_x, v + bot_y),
                    (u + w - 1 - inset_x, v + bot_y),
                ])
            for rx, ry in pts:
                self.px(rx, ry, STEEL_SPEC)
                if ry + 1 < v + h - 1:
                    self.px(rx, ry + 1, STEEL_DEEP)

    def fill_bronze_clean(self, u: int, v: int, w: int, h: int) -> None:
        """Sober aged bronze (#6E4E23 / #9E7334) with clean directional shading."""
        for dy in range(h):
            v_norm = dy / max(1, h - 1)
            for dx in range(w):
                u_norm = dx / max(1, w - 1)
                x, y = u + dx, v + dy
                if dy == 0 and h >= 2:
                    c = BRONZE_EDGE if dx < w - 1 else BRONZE_MID
                elif dy == h - 1 and h >= 2:
                    c = BRONZE_DEEP
                elif dx == 0 and w >= 3:
                    c = BRONZE_LIGHT
                elif dx == w - 1 and w >= 3:
                    c = BRONZE_DEEP
                else:
                    t = 0.15 + 0.65 * (1.0 - v_norm) + 0.2 * (1.0 - abs(u_norm - 0.35))
                    c = lerp_rgb(BRONZE_DARK, BRONZE_LIGHT, t)
                self.px(x, y, c)

    def fill_leather_clean(
        self,
        u: int,
        v: int,
        w: int,
        h: int,
        *,
        stitch: bool = True,
        steel_tip: bool = False,
    ) -> None:
        """Clean dark leather matching Thunderfang Axe — smooth bevels & subtle stitching."""
        for dy in range(h):
            v_norm = dy / max(1, h - 1)
            for dx in range(w):
                u_norm = dx / max(1, w - 1)
                x, y = u + dx, v + dy
                if steel_tip and dy >= h - 3:
                    if dy == h - 3:
                        c = STEEL_BEVEL if dx not in (0, w - 1) else STEEL_MID
                    elif dy == h - 1:
                        c = STEEL_DEEP
                    else:
                        c = STEEL_LIGHT if dx == w // 2 else STEEL_DARK
                    self.px(x, y, c)
                    continue

                if dy == 0 or dy == h - 1 or dx == 0 or dx == w - 1:
                    c = LEATHER_DEEP
                elif stitch and w >= 6 and (dx == 1 or dx == w - 2) and dy % 2 == 1:
                    c = LEATHER_STITCH
                else:
                    t = 0.25 + 0.45 * (1.0 - v_norm) + 0.25 * (1.0 - abs(u_norm - 0.45))
                    c = lerp_rgb(LEATHER_DARK, LEATHER_LIGHT, t)
                self.px(x, y, c)

    def fill_fur_clean(self, u: int, v: int, w: int, h: int, *, seed: int = 42) -> None:
        """
        Organic irregular dark charcoal wolf fur (#22252B base with #4A4F5A tufts).
        Flowing uneven downward hair clumps — zero gridded/chainmail pattern.
        """
        rng = random.Random(seed + u * 31 + v * 17)
        # Base dark charcoal coat with soft vertical darkening
        for dy in range(h):
            v_norm = dy / max(1, h - 1)
            for dx in range(w):
                base_c = lerp_rgb(FUR_DARK, FUR_DEEP, 0.25 + 0.55 * v_norm)
                self.px(u + dx, v + dy, shade(base_c, rng.uniform(-3.0, 3.0)))

        # Paint overlapping organic irregular fur tufts sweeping slightly diagonally downward
        num_tufts = max(14, (w * h) // 7)
        for _ in range(num_tufts):
            sx = rng.randint(0, w - 1)
            sy = rng.randint(0, max(0, h - 3))
            length = rng.randint(3, min(7, h - sy))
            drift = rng.choice((-1, 0, 0, 1))
            bright = rng.uniform(0.35, 1.0)
            cx = float(sx)
            for step in range(length):
                py = sy + step
                if py >= h:
                    break
                px = clamp(cx, 0, w - 1)
                t_tip = step / max(1, length - 1)
                # Brighter highlight along upper/mid lock, tapering into dark charcoal tip
                if t_tip < 0.65:
                    col = lerp_rgb(FUR_MID, FUR_LIGHT, bright * (1.0 - t_tip * 0.45))
                else:
                    col = lerp_rgb(FUR_DARK, FUR_DEEP, (t_tip - 0.5) * 1.4)
                self.px(u + px, v + py, col)
                # Soft shadow crease beside tuft root/mid for real 3D fur depth
                if step in (1, 2) and px + 1 < w:
                    cur = self.bp[u + px + 1, v + py]
                    self.px(u + px + 1, v + py, lerp_rgb(cur, FUR_DEEP, 0.45))
                if step % 2 == 1:
                    cx += drift * 0.5

        # Soft irregular dark tips along very bottom edge
        for dx in range(w):
            if rng.random() < 0.65:
                self.px(u + dx, v + h - 1, FUR_DEEP)

    def fill_cloak_clean(
        self,
        u: int,
        v: int,
        w: int,
        h: int,
        *,
        has_hem: bool = False,
        bronze_edge: bool = False,
    ) -> None:
        """
        Solid dark blue-charcoal cloth (#1B2230) with smooth vertical drapery folds.
        """
        for dy in range(h):
            for dx in range(w):
                x, y = u + dx, v + dy
                fold = math.sin(dx * 0.62 + 0.4) * 0.5 + 0.5
                top_ao = 0.58 + 0.42 * min(1.0, dy / 4.0)
                t = max(0.0, min(1.0, fold * top_ao))
                c = lerp_rgb(CLOAK_DEEP, CLOAK_LIGHT, t)

                if dx in (0, w - 1):
                    c = lerp_rgb(c, CLOAK_DEEP, 0.50)
                elif bronze_edge and dx in (1, w - 2) and (dy % 2 == 0):
                    c = lerp_rgb(CLOAK_MID, BRONZE_DARK, 0.55)

                if has_hem and dy == h - 3:
                    c = lerp_rgb(CLOAK_MID, BRONZE_DARK, 0.45 if (dx % 2 == 0) else 0.18)
                elif has_hem and dy == h - 2:
                    c = lerp_rgb(CLOAK_DEEP, CLOAK_TRIM, 0.45 if fold > 0.45 else 0.15)
                elif has_hem and dy == h - 1:
                    c = CLOAK_DEEP

                self.px(x, y, c)

    def fill_chainmail_clean(self, u: int, v: int, w: int, h: int) -> None:
        """Understated, crisp dark forged iron chainmail."""
        for dy in range(h):
            v_norm = dy / max(1, h - 1)
            for dx in range(w):
                x, y = u + dx, v + dy
                link = (dx + (dy % 2)) % 2
                if link == 0:
                    c = lerp_rgb(MAIL_MID, MAIL_LIGHT, 0.55 * (1.0 - v_norm))
                else:
                    c = MAIL_VOID if (dy % 2 == 0) else MAIL_DARK
                self.px(x, y, c)

    def fill_horn_clean(self, u: int, v: int, w: int, h: int, c_top: RGBA, c_bot: RGBA) -> None:
        """
        Smooth organic bone/ivory horn shading with subtle keratin rings.
        Zero sparks, zero runes, zero spots.
        """
        for dy in range(h):
            v_norm = dy / max(1, h - 1)
            for dx in range(w):
                x, y = u + dx, v + dy
                cyl = 1.0 - abs(v_norm - 0.28) * 1.1
                c = lerp_rgb(c_bot, c_top, max(0.0, min(1.0, cyl)))
                if dx % 3 == 1:
                    c = shade(c, -8)
                self.px(x, y, c)


def paint_atlas() -> Tuple[TextureCanvas, dict[str, Tuple[int, int, int, int]]]:
    """
    Paints the 128x128 Storm Jarl armor atlas + 100%-transparent emissive glowmask
    with automatic non-overlap validation.
    """
    cv = TextureCanvas(TEX_W, TEX_H)
    uv: dict[str, Tuple[int, int, int, int]] = {}
    used_rects: list[Tuple[str, int, int, int, int]] = []

    def reg(name: str, u: int, v: int, w: int, h: int) -> Tuple[int, int, int, int]:
        assert 0 <= u and 0 <= v and u + w <= TEX_W and v + h <= TEX_H, f"UV OOB {name}"
        for oname, ou, ov, ow, oh in used_rects:
            if not (u + w <= ou or ou + ow <= u or v + h <= ov or ov + oh <= v):
                raise AssertionError(f"UV overlap between {name} and {oname}")
        used_rects.append((name, u, v, w, h))
        uv[name] = (u, v, w, h)
        return (u, v, w, h)

    # =========================================================================
    # ROW 0 (v=0..26): HELMET, HORNS, BRONZE CROWN, BROOCH, CHEST MEDALLION
    # =========================================================================
    # 1. Helmet Frontal Bronze Crown / Forehead Rune Plate (14x12, FRONT FACE ONLY)
    r = reg("helm_crown_front", 0, 0, 14, 12)
    cv.fill_steel_clean(*r, border_bronze=True, rivets=False, cylindrical=False)
    # Recessed dark steel inner shield + forged bronze upper chevron crown
    for dy in range(2, 10):
        for dx in range(2, 12):
            cv.px(r[0] + dx, r[1] + dy, STEEL_DEEP if (dy in (2, 9) or dx in (2, 11)) else STEEL_DARK)
    # Forged bronze brow-crown chevron along upper forehead
    crown_pts = [
        (3, 2), (4, 2), (5, 1), (6, 1), (7, 1), (8, 1), (9, 2), (10, 2),
        (6, 2), (7, 2), (3, 9), (10, 9),
    ]
    for cx, cy in crown_pts:
        cv.px(r[0] + cx, r[1] + cy, BRONZE_EDGE if cy == 1 else BRONZE_LIGHT)
    # Razor-sharp 1px Nordic Algiz / Storm-Spear rune dead-center (never thick/blobby!)
    forehead_rune = [
        [(r[0] + 6, r[1] + 3), (r[0] + 6, r[1] + 9)],
        [(r[0] + 4, r[1] + 4), (r[0] + 6, r[1] + 6), (r[0] + 8, r[1] + 4)],
    ]
    cv.paint_lightning_network(
        forehead_rune,
        (r[0] + 3, r[1] + 2, r[0] + 11, r[1] + 10),
        hot_nodes=[(r[0] + 6, r[1] + 3), (r[0] + 6, r[1] + 6), (r[0] + 6, r[1] + 9)],
        halo_strength=0.18,
        halo_glow_alpha=24,
        tight_halo=True,
    )

    # 2. Helmet Plain Clean Dark Forged Steel (16x10)
    r = reg("helm_steel_plain", 16, 0, 16, 10)
    cv.fill_steel_clean(*r, rivets=True, cylindrical=True)

    # 3. Helmet Smooth Back Occipital Plate (16x10) — smooth steel + center seam, ZERO rune
    r = reg("helm_steel_back", 34, 0, 16, 10)
    cv.fill_steel_clean(*r, rivets=True, center_ridge=True, cylindrical=True)

    # 4. Helmet Forged V-Brow Plate (14x6) — dark forged steel with crisp aged-bronze lower trim
    r = reg("helm_brow", 52, 0, 14, 6)
    cv.fill_steel_clean(*r, bottom_bronze=True, rivets=False, cylindrical=False)
    for dx in range(1, 13):
        cv.px(r[0] + dx, r[1] + 1, STEEL_BEVEL)

    # 5. Helmet Angled Nasal Guard (6x12) — dark forged steel with raised aged-bronze ridge
    r = reg("helm_nasal", 68, 0, 6, 12)
    cv.fill_steel_clean(*r, rivets=False, cylindrical=False)
    for dy in range(1, 11):
        cv.px(r[0] + 2, r[1] + dy, BRONZE_EDGE if dy < 4 else BRONZE_LIGHT)
        cv.px(r[0] + 3, r[1] + dy, BRONZE_DARK)

    # 6. Helmet Sagittal Metallic Crest (6x16) — runs over dome & down the back nape
    r = reg("helm_crest", 76, 0, 6, 16)
    cv.fill_steel_clean(*r, rivets=False)
    for dy in range(1, 15):
        cv.px(r[0] + 2, r[1] + dy, BRONZE_EDGE if dy % 3 != 0 else BRONZE_LIGHT)
        cv.px(r[0] + 3, r[1] + dy, BRONZE_DARK)

    # 7. Sober Aged Bronze Trim & Horn Collars (10x8)
    r = reg("bronze_trim", 84, 0, 10, 8)
    cv.fill_bronze_clean(*r)

    # 8-12. Clean Curved Bone/Ivory Horns (5 tapered tones #D6C8B0 -> #3A322B)
    r = reg("horn_seg1", 96, 0, 10, 8)
    cv.fill_horn_clean(*r, HORN_IVORY, lerp_rgb(HORN_IVORY, HORN_BONE, 0.55))

    r = reg("horn_seg2", 108, 0, 10, 8)
    cv.fill_horn_clean(*r, HORN_BONE, lerp_rgb(HORN_BONE, HORN_TAUPE, 0.65))

    r = reg("horn_seg3", 118, 0, 10, 8)
    cv.fill_horn_clean(*r, HORN_TAUPE, lerp_rgb(HORN_TAUPE, HORN_DARK, 0.65))

    r = reg("horn_seg4", 96, 10, 10, 8)
    cv.fill_horn_clean(*r, HORN_DARK, lerp_rgb(HORN_DARK, HORN_TIP, 0.65))

    r = reg("horn_seg5", 108, 10, 10, 8)
    cv.fill_horn_clean(*r, lerp_rgb(HORN_DARK, HORN_TIP, 0.65), HORN_TIP)

    # 13. Sober Aged-Bronze Shoulder Brooch (10x10, non-emissive Norse knotwork)
    r = reg("nordic_brooch", 0, 14, 10, 10)
    cv.fill_steel_clean(*r, border_bronze=True)
    for dy in range(2, 8):
        for dx in range(2, 8):
            cv.px(r[0] + dx, r[1] + dy, BRONZE_DEEP)
    knot = [
        (3, 2), (6, 2),
        (2, 3), (4, 3), (5, 3), (7, 3),
        (3, 4), (4, 4), (5, 4), (6, 4),
        (3, 5), (4, 5), (5, 5), (6, 5),
        (2, 6), (4, 6), (5, 6), (7, 6),
        (3, 7), (6, 7),
    ]
    for kx, ky in knot:
        cv.px(r[0] + kx, r[1] + ky, BRONZE_EDGE if (kx + ky) % 2 == 0 else BRONZE_MID)

    # 14. Raised Chest Runic Medallion Core (14x14 — matches Thunderfang Axe's Nordic 'X' block!)
    r = reg("chest_medallion", 12, 12, 14, 14)
    cv.fill_steel_clean(*r, border_bronze=True, rivets=False)
    for dy in range(2, 12):
        for dx in range(2, 12):
            on_inner_frame = dx in (2, 11) or dy in (2, 11)
            if on_inner_frame:
                c = STEEL_DEEP
            else:
                d_c = math.hypot(dx - 6.5, dy - 6.5) / 6.0
                c = lerp_rgb(STEEL_MID, STEEL_DEEP, min(1.0, d_c * 0.75))
            cv.px(r[0] + dx, r[1] + dy, c)
    # Corner bronze rivets
    for rx, ry in ((2, 2), (11, 2), (2, 11), (11, 11)):
        cv.px(r[0] + rx, r[1] + ry, BRONZE_EDGE)
    # Crisp glowing Nordic 'X' / Gebo rune + top/bottom diamond sparks
    medallion_rune = [
        [(r[0] + 4, r[1] + 4), (r[0] + 9, r[1] + 9)],
        [(r[0] + 9, r[1] + 4), (r[0] + 4, r[1] + 9)],
        [(r[0] + 6, r[1] + 3), (r[0] + 7, r[1] + 3)],
        [(r[0] + 6, r[1] + 10), (r[0] + 7, r[1] + 10)],
    ]
    cv.paint_lightning_network(
        medallion_rune,
        (r[0] + 2, r[1] + 2, r[0] + 12, r[1] + 12),
        hot_nodes=[(r[0] + 6, r[1] + 6), (r[0] + 7, r[1] + 7), (r[0] + 6, r[1] + 7), (r[0] + 7, r[1] + 6)],
        halo_strength=0.22,
        halo_glow_alpha=32,
        tight_halo=True,
    )

    # =========================================================================
    # ROW 1 (v=28..56): SCULPTED V-CUIRASS, STRAPS, BELT, WOLF FUR, TUNIC
    # =========================================================================
    # 15. Sculpted Beveled Pectoral Wing Plate (16x12) — clean forged steel
    r = reg("chest_pectoral", 0, 28, 16, 12)
    cv.fill_steel_clean(*r, rivets=True, cylindrical=False)
    # Diagonal sculpted pectoral bevel line
    for dx in range(2, 14):
        by = 9 - (dx // 5)
        cv.px(r[0] + dx, r[1] + by, STEEL_DEEP)
        if by + 1 < 11:
            cv.px(r[0] + dx, r[1] + by + 1, STEEL_BEVEL)

    # 16. Tapered V-Sternum / Rib Plate (14x12) — clean forged steel with sharp center keel
    r = reg("chest_sternum", 18, 28, 14, 12)
    cv.fill_steel_clean(*r, rivets=True, center_ridge=True, cylindrical=False)
    # Subtle V-chevron articulation seam
    for dx in range(2, 6):
        cv.px(r[0] + dx, r[1] + 5 + (dx - 2) // 2, STEEL_DEEP)
        cv.px(r[0] + (13 - dx), r[1] + 5 + (dx - 2) // 2, STEEL_DEEP)

    # 17. Clean Back Cuirass Plate (16x14)
    r = reg("chest_back_plate", 34, 28, 16, 14)
    cv.fill_steel_clean(*r, rivets=True, center_ridge=True)

    # 18. Diagonal Dark Leather Chest Strap with Steel Rivets (8x14)
    r = reg("chest_strap", 52, 28, 8, 14)
    cv.fill_leather_clean(*r, stitch=True)
    for ry in (3, 7, 11):
        cv.px(r[0] + 3, r[1] + ry, STEEL_SPEC)
        cv.px(r[0] + 4, r[1] + ry, STEEL_BEVEL)
        cv.px(r[0] + 3, r[1] + ry + 1, LEATHER_DEEP)

    # 19. Wide Dark Leather War Belt (18x6)
    r = reg("belt_leather", 62, 28, 18, 6)
    cv.fill_leather_clean(*r, stitch=True)
    for rx in (3, 7, 10, 14):
        cv.px(r[0] + rx, r[1] + 2, STEEL_SPEC)
        cv.px(r[0] + rx, r[1] + 3, LEATHER_DEEP)

    # 20. Aged-Bronze Belt Buckle with crisp 1px runic mark (10x8)
    r = reg("belt_buckle", 82, 28, 10, 8)
    cv.fill_steel_clean(*r, border_bronze=True)
    for dy in range(2, 6):
        for dx in range(2, 8):
            cv.px(r[0] + dx, r[1] + dy, STEEL_DEEP)
    buckle_rune = [
        [(r[0] + 4, r[1] + 2), (r[0] + 5, r[1] + 3), (r[0] + 4, r[1] + 4), (r[0] + 5, r[1] + 5)],
    ]
    cv.paint_lightning_network(
        buckle_rune,
        (r[0] + 2, r[1] + 2, r[0] + 8, r[1] + 6),
        hot_nodes=[(r[0] + 5, r[1] + 3), (r[0] + 4, r[1] + 4)],
        halo_strength=0.16,
        halo_glow_alpha=24,
        tight_halo=True,
    )

    # 21. Dark Charcoal Wolf Fur Mantle (22x14)
    r = reg("wolf_fur_dark", 94, 28, 22, 14)
    cv.fill_fur_clean(*r)

    # 22. Dark Charcoal Wolf Fur Boot Cuff (12x10)
    r = reg("wolf_fur_cuff", 116, 28, 12, 10)
    cv.fill_fur_clean(*r)

    # 23. Dark Brown Leather Tunic (14x14)
    r = reg("leather_tunic", 0, 42, 14, 14)
    cv.fill_leather_clean(*r, stitch=True)

    # =========================================================================
    # ROW 2 (v=44..70): EPIC CLOAK + EMBLEM, ASYMMETRIC PAULDRONS, VAMBRACES
    # =========================================================================
    # 24. Solid Dark Blue-Charcoal Cloak Cloth (18x22)
    r = reg("cloak_cloth", 16, 44, 18, 22)
    cv.fill_cloak_clean(*r, has_hem=False, bronze_edge=True)

    # 25. Cloak Center-Back Panel with Sober Aged-Bronze Nordic Emblem + Subtle Emissive Core (24x24)
    # Note: mapped onto an ~11.6 x 6.4 panel (~1.8:1 wide), so draw tall & narrow in UV space
    # for crisp, heroic vertical proportions in 3D!
    r = reg("cloak_back_emblem", 36, 44, 24, 24)
    cv.fill_cloak_clean(*r, has_hem=False, bronze_edge=True)
    u0, v0 = r[0], r[1]
    emblem_bronze_main = [
        # Outer tall Nordic spear-diamond frame (narrower in U so it renders crisp & regal)
        (11, 1), (12, 1),
        (10, 2), (13, 2),
        (10, 3), (13, 3),
        (9, 4), (14, 4),
        (9, 5), (14, 5),
        (8, 6), (15, 6),
        (8, 7), (15, 7),
        (7, 8), (16, 8),
        (7, 9), (16, 9),
        (7, 10), (16, 10),
        (7, 11), (16, 11),
        (8, 12), (15, 12),
        (8, 13), (15, 13),
        (9, 14), (14, 14),
        (9, 15), (14, 15),
        (10, 16), (13, 16),
        (10, 17), (13, 17),
        (11, 18), (12, 18),
        # Elongated lower spear shaft & forked finial
        (11, 19), (12, 19),
        (11, 20), (12, 20),
        (10, 21), (13, 21),
        (11, 22), (12, 22),
        # Inner Nordic chevron wings
        (9, 7), (10, 5), (11, 4), (12, 4), (13, 5), (14, 7),
        (9, 12), (10, 14), (11, 15), (12, 15), (13, 14), (14, 12),
        # Side heraldic rune prongs
        (5, 9), (6, 9), (17, 9), (18, 9),
        (6, 10), (17, 10),
    ]
    for ex, ey in emblem_bronze_main:
        col = BRONZE_LIGHT if (ey < 11 and (ex + ey) % 2 == 0) else BRONZE_MID
        cv.px(u0 + ex, v0 + ey, lerp_rgb(CLOAK_MID, col, 0.88))
    for ex, ey in ((11, 0), (12, 0), (11, 23), (12, 23)):
        cv.px(u0 + ex, v0 + ey, BRONZE_DEEP)
    # Subtle glowing vertical runic diamond core dead-center inside the emblem
    cloak_core = [
        [(u0 + 11, v0 + 7), (u0 + 12, v0 + 7)],
        [(u0 + 11, v0 + 8), (u0 + 12, v0 + 8)],
        [(u0 + 10, v0 + 9), (u0 + 13, v0 + 9)],
        [(u0 + 10, v0 + 10), (u0 + 13, v0 + 10)],
        [(u0 + 11, v0 + 11), (u0 + 12, v0 + 11)],
        [(u0 + 11, v0 + 12), (u0 + 12, v0 + 12)],
    ]
    cv.paint_lightning_network(
        cloak_core,
        (u0 + 9, v0 + 6, u0 + 15, v0 + 14),
        hot_nodes=[(u0 + 11, v0 + 9), (u0 + 12, v0 + 10)],
        halo_strength=0.14,
        halo_glow_alpha=20,
        tight_halo=True,
    )

    # 26. Tattered Dark Blue-Charcoal Cloak Hem (14x12) with asymmetric transparent bottom 3-4px
    r = reg("cloak_hem", 62, 44, 14, 12)
    cv.fill_cloak_clean(*r, has_hem=False, bronze_edge=False)
    # Asymmetric tattered cutout depths (0..4 px transparent at bottom edge)
    tear_depths = [1, 0, 2, 3, 2, 1, 0, 1, 3, 4, 2, 1, 0, 2]
    for dx in range(r[2]):
        cut = tear_depths[dx % len(tear_depths)]
        bottom_solid = r[3] - 1 - cut
        # Subtle worn bronze/dark fray just above the torn edge
        if bottom_solid - 1 >= 0:
            cv.px(r[0] + dx, r[1] + bottom_solid - 1, lerp_rgb(CLOAK_MID, BRONZE_DARK, 0.38 if dx % 2 == 0 else 0.15))
        if bottom_solid >= 0:
            cv.px(r[0] + dx, r[1] + bottom_solid, CLOAK_DEEP)
        for dy in range(bottom_solid + 1, r[3]):
            cv.px(r[0] + dx, r[1] + dy, (0, 0, 0, 0))

    # 27. LEFT Heavy Pauldron Upper Plate (16x12) — dark steel + bronze upper trim + branching 1px cracks
    r = reg("pauldron_left_upper", 78, 44, 16, 12)
    cv.fill_steel_clean(*r, top_bronze=True, rivets=True, cylindrical=True)
    pl_cracks = [
        [(r[0] + 2, r[1] + 5), (r[0] + 5, r[1] + 5), (r[0] + 7, r[1] + 7), (r[0] + 10, r[1] + 6), (r[0] + 13, r[1] + 8)],
        [(r[0] + 7, r[1] + 7), (r[0] + 6, r[1] + 9), (r[0] + 4, r[1] + 10)],
        [(r[0] + 10, r[1] + 6), (r[0] + 12, r[1] + 4)],
    ]
    cv.paint_lightning_network(
        pl_cracks,
        (r[0] + 2, r[1] + 3, r[0] + 14, r[1] + 11),
        hot_nodes=[(r[0] + 5, r[1] + 5), (r[0] + 7, r[1] + 7), (r[0] + 10, r[1] + 6)],
        halo_strength=0.16,
        halo_glow_alpha=24,
        tight_halo=True,
    )

    # 28. LEFT Lower Stepped Pauldron Lame (14x10) — dark steel + subtle 1px lightning spark continuation
    r = reg("pauldron_left_lower", 96, 44, 14, 10)
    cv.fill_steel_clean(*r, rivets=True, cylindrical=True)
    pll_cracks = [
        [(r[0] + 4, r[1] + 2), (r[0] + 6, r[1] + 4), (r[0] + 9, r[1] + 4), (r[0] + 10, r[1] + 6)],
    ]
    cv.paint_lightning_network(
        pll_cracks,
        (r[0] + 2, r[1] + 1, r[0] + 12, r[1] + 8),
        hot_nodes=[(r[0] + 6, r[1] + 4)],
        halo_strength=0.14,
        halo_glow_alpha=20,
        tight_halo=True,
    )

    # 29. RIGHT Armored Pauldron Steel Plate (16x12) — dark steel + branching 1px electric cracks (beneath fur)
    r = reg("pauldron_right_plate", 112, 44, 16, 12)
    cv.fill_steel_clean(*r, top_bronze=True, rivets=True, cylindrical=True)
    pr_cracks = [
        [(r[0] + 13, r[1] + 5), (r[0] + 10, r[1] + 6), (r[0] + 7, r[1] + 5), (r[0] + 5, r[1] + 8), (r[0] + 3, r[1] + 9)],
        [(r[0] + 7, r[1] + 5), (r[0] + 8, r[1] + 8), (r[0] + 10, r[1] + 10)],
    ]
    cv.paint_lightning_network(
        pr_cracks,
        (r[0] + 2, r[1] + 3, r[0] + 14, r[1] + 11),
        hot_nodes=[(r[0] + 10, r[1] + 6), (r[0] + 7, r[1] + 5), (r[0] + 5, r[1] + 8)],
        halo_strength=0.16,
        halo_glow_alpha=24,
        tight_halo=True,
    )

    # 30. Pauldron Front/Back/Top Steel Side Face (14x10)
    r = reg("pauldron_side", 78, 58, 14, 10)
    cv.fill_steel_clean(*r, top_bronze=True, rivets=False, cylindrical=False)

    # 31. Forged Pauldron Ridge / Crest Keel (10x10)
    r = reg("pauldron_crest", 94, 58, 10, 10)
    cv.fill_steel_clean(*r, top_bronze=True, rivets=False, center_ridge=True)

    # 32. Vambrace Outer Steel Plate (10x12) — clean dark steel + crisp 1px runic crack
    r = reg("vambrace_plate", 106, 58, 10, 12)
    cv.fill_steel_clean(*r, rivets=False, cylindrical=True)
    v_rune = [
        [(r[0] + 4, r[1] + 2), (r[0] + 5, r[1] + 4), (r[0] + 4, r[1] + 6), (r[0] + 5, r[1] + 8), (r[0] + 4, r[1] + 10)],
        [(r[0] + 5, r[1] + 4), (r[0] + 7, r[1] + 5)],
    ]
    cv.paint_lightning_network(
        v_rune,
        (r[0] + 2, r[1] + 1, r[0] + 8, r[1] + 11),
        hot_nodes=[(r[0] + 5, r[1] + 4), (r[0] + 4, r[1] + 6), (r[0] + 5, r[1] + 8)],
        halo_strength=0.16,
        halo_glow_alpha=22,
        tight_halo=True,
    )

    # 33. Detailed Forearm Vambrace Sleeve (10x12) — aged-bronze top/bottom rims + dark leather crossed straps
    r = reg("vambrace_sleeve", 118, 58, 10, 12)
    cv.fill_steel_clean(*r, top_bronze=True, bottom_bronze=True, rivets=False, cylindrical=True)
    # Extra lower bronze rim line for crisp wrist framing
    for dx in range(1, 9):
        cv.px(r[0] + dx, r[1] + 10, BRONZE_LIGHT if dx < 6 else BRONZE_DARK)
    # Dark leather crossed straps across forearm front/back with steel rivets
    for step in range(6):
        dy = 3 + step
        x1 = 1 + step
        x2 = 8 - step
        for sx in (x1, x2):
            if 1 <= sx <= 8:
                cv.px(r[0] + sx, r[1] + dy, LEATHER_LIGHT if step in (2, 3) else LEATHER_MID)
                if sx + 1 <= 8:
                    cv.px(r[0] + sx + 1, r[1] + dy, LEATHER_DEEP)
    # Center strap intersection steel stud
    cv.px(r[0] + 4, r[1] + 6, STEEL_SPEC)
    cv.px(r[0] + 5, r[1] + 6, STEEL_BEVEL)

    # =========================================================================
    # ROW 3 (v=72..90): ARM WRAPS, CHAINMAIL, 2-LAYER TASSETS, KNEES, GREAVES, BOOTS
    # =========================================================================
    # 34. Upper-Arm Leather Wraps (12x10)
    r = reg("arm_leather_wrap", 0, 72, 12, 10)
    cv.fill_leather_clean(*r, stitch=False)
    for dy in (3, 6):
        for dx in range(1, 11):
            cv.px(r[0] + dx, r[1] + dy, LEATHER_DEEP)
            cv.px(r[0] + dx, r[1] + dy + 1, LEATHER_LIGHT)

    # 35. Dark Forged Iron Chainmail Leggings (16x18)
    r = reg("chainmail_leg", 14, 72, 16, 18)
    cv.fill_chainmail_clean(*r)

    # 36. Under-Layer Leather Battle Tasset with Steel Tip (12x14)
    r = reg("tasset_leather", 32, 72, 12, 14)
    cv.fill_leather_clean(*r, stitch=True, steel_tip=True)
    for dy in range(1, 11):
        cv.px(r[0] + 5, r[1] + dy, LEATHER_DEEP)
        cv.px(r[0] + 6, r[1] + dy, LEATHER_LIGHT)

    # 37. Outer-Layer Beveled Forged Steel Tasset Plate (14x12)
    r = reg("tasset_steel", 46, 72, 14, 12)
    cv.fill_steel_clean(*r, bottom_bronze=True, rivets=True, center_ridge=True, cylindrical=False)

    # 38. Sculpted Dark Steel Knee Guard / Poleyn (12x10)
    r = reg("knee_guard", 62, 72, 12, 10)
    cv.fill_steel_clean(*r, top_bronze=True, rivets=False, center_ridge=True)

    # 39. Boot Leather & Dark Steel Strapped Shaft (14x14)
    r = reg("boot_shaft", 76, 72, 14, 14)
    cv.fill_leather_clean(*r, stitch=True)
    for band_y in (3, 8):
        for dx in range(1, 13):
            cv.px(r[0] + dx, r[1] + band_y, STEEL_BEVEL if dx in (2, 11) else STEEL_LIGHT)
            cv.px(r[0] + dx, r[1] + band_y + 1, STEEL_DEEP)

    # 40. Sculpted Front Shin Greave Plate (10x12)
    r = reg("boot_greave", 92, 72, 10, 12)
    cv.fill_steel_clean(*r, top_bronze=True, rivets=False, center_ridge=True, cylindrical=True)

    # 41. Boot Dark Steel Sabaton Toe Cap (12x10)
    r = reg("boot_toe_steel", 104, 72, 12, 10)
    cv.fill_steel_clean(*r, rivets=True, center_ridge=True, cylindrical=True)

    # 42. Boot Heavy Armored Sole (14x6)
    r = reg("boot_sole", 104, 84, 14, 6)
    cv.fill_leather_clean(*r, stitch=False)
    for dx in range(14):
        cv.px(r[0] + dx, r[1] + 0, STEEL_DARK)
        cv.px(r[0] + dx, r[1] + 5, LEATHER_DEEP)

    # 43. Outer Greave / Ankle Steel Plate with 1px runic vein (10x12)
    r = reg("boot_ankle_plate", 118, 72, 10, 12)
    cv.fill_steel_clean(*r, rivets=False, cylindrical=True)
    b_rune = [
        [(r[0] + 4, r[1] + 2), (r[0] + 5, r[1] + 4), (r[0] + 4, r[1] + 6), (r[0] + 5, r[1] + 9)],
        [(r[0] + 4, r[1] + 6), (r[0] + 2, r[1] + 7)],
    ]
    cv.paint_lightning_network(
        b_rune,
        (r[0] + 1, r[1] + 1, r[0] + 9, r[1] + 11),
        hot_nodes=[(r[0] + 5, r[1] + 4), (r[0] + 4, r[1] + 6)],
        halo_strength=0.16,
        halo_glow_alpha=22,
        tight_halo=True,
    )

    # =========================================================================
    # ROW 4 (v=96..128): ULTRA-CRISP 3D LIGHTNING SPARK CARDS (TRANSPARENT BG)
    # Exact style of build_thunderfang_axe.py
    # =========================================================================
    # 44. 3D Spark Card A (20x20) — crackling shoulder arc A
    r = reg("spark_card_a", 0, 96, 20, 20)
    spark_a = [
        [(r[0] + 3, r[1] + 17), (r[0] + 6, r[1] + 13), (r[0] + 5, r[1] + 9), (r[0] + 10, r[1] + 6), (r[0] + 14, r[1] + 3)],
        [(r[0] + 10, r[1] + 6), (r[0] + 13, r[1] + 8)],
    ]
    cv.paint_lightning_network(
        spark_a,
        (r[0], r[1], r[0] + 20, r[1] + 20),
        hot_nodes=[(r[0] + 6, r[1] + 13), (r[0] + 10, r[1] + 6), (r[0] + 14, r[1] + 3)],
        transparent_bg=True,
    )
    for sx, sy in ((r[0] + 8, r[1] + 3), (r[0] + 16, r[1] + 11)):
        cv.px(sx, sy, GOLD_CRACK)
        cv.gpx(sx, sy, CORE_WHITE)

    # 45. 3D Spark Card B (20x20) — crackling shoulder arc B
    r = reg("spark_card_b", 24, 96, 20, 20)
    spark_b = [
        [(r[0] + 16, r[1] + 16), (r[0] + 12, r[1] + 13), (r[0] + 13, r[1] + 9), (r[0] + 8, r[1] + 5), (r[0] + 5, r[1] + 4)],
        [(r[0] + 12, r[1] + 13), (r[0] + 8, r[1] + 14)],
    ]
    cv.paint_lightning_network(
        spark_b,
        (r[0], r[1], r[0] + 20, r[1] + 20),
        hot_nodes=[(r[0] + 12, r[1] + 13), (r[0] + 8, r[1] + 5), (r[0] + 5, r[1] + 4)],
        transparent_bg=True,
    )
    for sx, sy in ((r[0] + 15, r[1] + 6), (r[0] + 4, r[1] + 10)):
        cv.px(sx, sy, GOLD_CRACK)
        cv.gpx(sx, sy, CORE_WHITE)

    # 46. Guaranteed 100% transparent UV patch for thin 0.05 spark card edges
    reg("transparent_px", 124, 124, 4, 4)

    return cv, uv


# ---------------------------------------------------------------------------
# Geometry Helpers (Per-Face UV, Zero Z-Fighting)
# ---------------------------------------------------------------------------
def face_uv(region: Tuple[int, int, int, int]) -> dict[str, list[int]]:
    u, v, w, h = region
    return {"uv": [u, v], "uv_size": [w, h]}


def make_cube(
    origin: Tuple[float, float, float],
    size: Tuple[float, float, float],
    uv_all: Tuple[int, int, int, int],
    *,
    north: Tuple[int, int, int, int] | None = None,
    south: Tuple[int, int, int, int] | None = None,
    east: Tuple[int, int, int, int] | None = None,
    west: Tuple[int, int, int, int] | None = None,
    up: Tuple[int, int, int, int] | None = None,
    down: Tuple[int, int, int, int] | None = None,
    pivot: Tuple[float, float, float] | None = None,
    rotation: Tuple[float, float, float] | None = None,
) -> dict[str, Any]:
    cube: dict[str, Any] = {
        "origin": [round(origin[0], 4), round(origin[1], 4), round(origin[2], 4)],
        "size": [round(size[0], 4), round(size[1], 4), round(size[2], 4)],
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
        cube["pivot"] = [round(pivot[0], 4), round(pivot[1], 4), round(pivot[2], 4)]
    if rotation is not None:
        cube["rotation"] = [round(rotation[0], 3), round(rotation[1], 3), round(rotation[2], 3)]
    return cube


def make_spark_card(
    origin: Tuple[float, float, float],
    size: Tuple[float, float, float],
    card_uv: Tuple[int, int, int, int],
    trans_uv: Tuple[int, int, int, int],
    *,
    thin_axis: str,
    pivot: Tuple[float, float, float],
    rotation: Tuple[float, float, float],
) -> dict[str, Any]:
    """Ultra-thin 0.05 3D emissive lightning spark card with transparent edges."""
    if thin_axis == "x":
        return make_cube(
            origin, size, trans_uv,
            west=card_uv, east=card_uv,
            pivot=pivot, rotation=rotation,
        )
    if thin_axis == "z":
        return make_cube(
            origin, size, trans_uv,
            north=card_uv, south=card_uv,
            pivot=pivot, rotation=rotation,
        )
    raise ValueError(f"Unsupported thin_axis: {thin_axis}")


def mirror_x_cube(cube: dict[str, Any]) -> dict[str, Any]:
    """Mirrors a cube across X=0 (Right <-> Left) cleanly for Bedrock/GeckoLib coordinates."""
    ox, oy, oz = cube["origin"]
    sx, sy, sz = cube["size"]
    m: dict[str, Any] = {
        "origin": [round(-(ox + sx), 4), oy, oz],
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
        m["pivot"] = [round(-px, 4), py, pz]
    if "rotation" in cube:
        rx, ry, rz = cube["rotation"]
        m["rotation"] = [rx, round(-ry, 3), round(-rz, 3)]
    return m


def build_curved_horn_cubes(
    side: int,
    uv: dict[str, Tuple[int, int, int, int]],
) -> list[dict[str, Any]]:
    """
    Long, thick-rooted curved Viking war-horns sweeping boldly outward, FORWARD,
    and UPWARD with stepped aged-bronze base collar rings.
    side = -1 for Right (-X), +1 for Left (+X).
    """
    cubes: list[dict[str, Any]] = []

    # Stepped aged-bronze base socket + heavy collar ring (shifted for expanded 9.9px dome)
    socket = make_cube(
        (-5.45, 29.60, -2.40),
        (0.88, 2.60, 2.60),
        uv["bronze_trim"],
        pivot=(-5.05, 30.90, -1.10),
        rotation=(0.0, -14.0, 8.0),
    )
    collar = make_cube(
        (-6.05, 29.80, -2.50),
        (0.80, 2.40, 2.40),
        uv["bronze_trim"],
        pivot=(-5.65, 31.00, -1.30),
        rotation=(0.0, -18.0, 12.0),
    )
    cubes.append(mirror_x_cube(socket) if side > 0 else socket)
    cubes.append(mirror_x_cube(collar) if side > 0 else collar)

    # 5 seamlessly aligned tapered bone segments sweeping forward (-Z) and upward (+Y)
    # (Positive rz tilts -X smoothly UP along the arc in Bedrock/GeckoLib coordinates)
    right_segments = [
        # (cx, cy, cz, sx, sy, sz, rx, ry, rz, tex_key)
        (-6.55, 31.05, -1.57, 2.30, 2.08, 2.08, 0.0, -22.0, 14.0, "horn_seg1"),
        (-8.02, 31.67, -2.29, 2.40, 1.72, 1.72, 0.0, -24.0, 32.0, "horn_seg2"),
        (-9.24, 32.81, -3.01, 2.35, 1.38, 1.38, 0.0, -20.0, 54.0, "horn_seg3"),
        (-9.94, 34.35, -3.57, 2.20, 1.02, 1.02, 0.0, -12.0, 76.0, "horn_seg4"),
        (-10.04, 36.03, -3.87, 2.00, 0.64, 0.64, 0.0,  -5.0, 94.0, "horn_seg5"),
    ]

    for cx, cy, cz, sx, sy, sz, rx, ry, rz, tkey in right_segments:
        c = make_cube(
            (cx - sx / 2.0, cy - sy / 2.0, cz - sz / 2.0),
            (sx, sy, sz),
            uv[tkey],
            pivot=(cx, cy, cz),
            rotation=(rx, ry, rz),
        )
        if side > 0:
            c = mirror_x_cube(c)
        cubes.append(c)

    return cubes


def build_geometry(uv: dict[str, Tuple[int, int, int, int]]) -> dict[str, Any]:
    bones: list[dict[str, Any]] = []

    # =========================================================================
    # 1. armorHead — pivot [0, 24, 0]
    # Heroic Storm Jarl Warhelm: aggressive V-scowl brow, pointed bronze forehead
    # crown with crisp 1px rune (FRONT ONLY), angled tapered nasal, beveled cheek
    # plates, smooth rear plates with full sagittal crest, long forward-swept horns.
    # =========================================================================
    head: list[dict[str, Any]] = []

    # Main dome (9.9x3.65x9.9 — cleanly encloses 9x9x9 player outer hair layer with ~0.45px margin!)
    head.append(make_cube(
        (-4.95, 29.2, -4.95), (9.9, 3.65, 9.9),
        uv["helm_steel_plain"],
        south=uv["helm_steel_back"],
    ))
    # Mid tapered dome tier (sits completely above Y=32.5 outer hair top)
    head.append(make_cube(
        (-4.25, 32.85, -4.25), (8.5, 1.05, 8.5),
        uv["helm_steel_plain"],
        south=uv["helm_steel_back"],
    ))
    # Top rounded crown cap
    head.append(make_cube(
        (-3.05, 33.9, -3.05), (6.1, 0.62, 6.1),
        uv["helm_steel_plain"],
    ))
    # Prominent forged sagittal metallic crest running from forehead over crown down the nape
    head.append(make_cube(
        (-0.66, 33.65, -4.85), (1.32, 1.15, 9.75),
        uv["helm_crest"],
    ))
    head.append(make_cube(
        (-0.36, 34.5, -3.8), (0.72, 0.68, 7.8),
        uv["helm_crest"],
    ))
    head.append(make_cube(
        (-0.58, 25.4, 4.68), (1.16, 8.25, 0.70),
        uv["helm_crest"],
    ))

    # Dedicated Frontal Bronze Crown / Forehead Rune Plate (NORTH FACE ONLY, flush profile)
    head.append(make_cube(
        (-2.35, 29.45, -5.24), (4.7, 3.15, 0.44),
        uv["bronze_trim"],
        north=uv["helm_crown_front"],
        south=uv["helm_steel_plain"],
    ))
    head.append(make_cube(
        (-1.35, 32.4, -5.06), (2.7, 1.25, 0.46),
        uv["bronze_trim"],
        pivot=(0.0, 32.45, -4.82),
        rotation=(-16.0, 0.0, 0.0),
    ))

    # Aggressive Forged V-Shaped Brow (fierce V-scowl: outer corners angled UP, nose apex DOWN!)
    brow_r = make_cube(
        (-5.38, 28.25, -5.46), (5.48, 1.0, 0.68),
        uv["helm_brow"],
        pivot=(0.0, 28.50, -5.12),
        rotation=(0.0, -7.0, 15.0),
    )
    head.append(brow_r)
    head.append(mirror_x_cube(brow_r))
    head.append(make_cube(
        (-0.76, 27.9, -5.68), (1.52, 1.52, 0.58),
        uv["bronze_trim"],
        pivot=(0.0, 28.66, -5.39),
        rotation=(0.0, 0.0, 45.0),
    ))

    # Angled 2-tier Tapered Nasal Guard
    head.append(make_cube(
        (-0.58, 26.55, -5.56), (1.16, 2.2, 0.52),
        uv["helm_nasal"],
        pivot=(0.0, 28.7, -5.32),
        rotation=(-8.0, 0.0, 0.0),
    ))
    head.append(make_cube(
        (-0.44, 25.2, -5.76), (0.88, 1.5, 0.44),
        uv["helm_nasal"],
        pivot=(0.0, 26.7, -5.52),
        rotation=(-14.0, 0.0, 0.0),
    ))

    # Smooth Rear Occipital Plate + Angled Nape Guard (clears Z=+4.5 & X=±4.5 outer hair, ZERO runes)
    head.append(make_cube(
        (-4.98, 25.35, 4.38), (9.96, 3.9, 0.72),
        uv["helm_steel_back"],
    ))
    head.append(make_cube(
        (-4.72, 23.65, 4.58), (9.44, 1.85, 0.66),
        uv["helm_steel_back"],
        pivot=(0.0, 25.35, 4.88),
        rotation=(14.0, 0.0, 0.0),
    ))

    # Multi-plane Beveled Temple & Cheek Guards (clears X=±4.5 side hair while keeping eyes open)
    temple_r = make_cube(
        (-5.12, 25.65, -0.75), (0.72, 3.65, 5.75),
        uv["helm_steel_plain"],
    )
    cheek_upper_r = make_cube(
        (-5.20, 25.75, -3.95), (0.72, 3.55, 3.35),
        uv["helm_steel_plain"],
        pivot=(-4.85, 27.5, -0.8),
        rotation=(0.0, 8.0, -4.5),
    )
    cheek_jaw_r = make_cube(
        (-4.98, 24.05, -4.25), (0.66, 2.05, 2.55),
        uv["helm_brow"],
        pivot=(-4.65, 25.9, -2.6),
        rotation=(-8.0, 16.0, -9.5),
    )
    for part in (temple_r, cheek_upper_r, cheek_jaw_r):
        head.append(part)
        head.append(mirror_x_cube(part))

    # Heroic long curved bone/ivory horns with bronze base collars
    head.extend(build_curved_horn_cubes(-1, uv))
    head.extend(build_curved_horn_cubes(+1, uv))

    bones.append({
        "name": "armorHead",
        "pivot": [0, 24, 0],
        "cubes": head,
    })

    # =========================================================================
    # 2. armorBody — pivot [0, 24, 0]
    # Sculpted V-tapered dark forged steel cuirass + raised runic chest medallion
    # (matching Thunderfang Axe) + diagonal leather straps + thick 3D stepped
    # wolf-fur mantle + war belt with 2-layer center fauld.
    # =========================================================================
    body: list[dict[str, Any]] = []

    # Dark brown leather tunic undershell
    body.append(make_cube(
        (-4.15, 12.0, -2.25), (8.3, 12.0, 4.5),
        uv["leather_tunic"],
    ))

    # Sculpted V-Cuirass: base upper chest + angled beveled left/right pectoral wings
    body.append(make_cube(
        (-4.52, 18.2, -2.72), (9.04, 4.65, 0.72),
        uv["helm_steel_plain"],
    ))
    pec_r = make_cube(
        (-4.68, 18.25, -3.12), (4.62, 4.25, 0.68),
        uv["helm_steel_plain"],
        north=uv["chest_pectoral"],
        pivot=(-0.35, 20.3, -2.78),
        rotation=(4.0, -9.0, 6.5),
    )
    body.append(pec_r)
    body.append(mirror_x_cube(pec_r))

    # Tapered V-Sternum & lower ribcage plates (replaces flat rectangular ab bricks)
    body.append(make_cube(
        (-3.55, 15.9, -2.95), (7.1, 2.75, 0.66),
        uv["helm_steel_plain"],
        north=uv["chest_sternum"],
        pivot=(0.0, 18.5, -2.62),
        rotation=(-5.0, 0.0, 0.0),
    ))
    body.append(make_cube(
        (-2.8, 14.05, -2.78), (5.6, 2.1, 0.58),
        uv["helm_steel_plain"],
        north=uv["chest_sternum"],
    ))

    # Diagonal riveted leather cross-straps anchoring the chestplate & medallion
    strap_r = make_cube(
        (-2.75, 14.2, -3.26), (1.1, 7.6, 0.32),
        uv["chest_strap"],
        pivot=(-2.2, 18.0, -3.10),
        rotation=(0.0, 0.0, -22.0),
    )
    body.append(strap_r)
    body.append(mirror_x_cube(strap_r))

    # Raised Central Runic Chest Medallion (bronze diamond bezel + glowing Nordic 'X' core)
    body.append(make_cube(
        (-1.62, 18.42, -3.46), (3.24, 3.24, 0.54),
        uv["bronze_trim"],
        pivot=(0.0, 20.04, -3.19),
        rotation=(0.0, 0.0, 45.0),
    ))
    body.append(make_cube(
        (-1.42, 18.62, -3.68), (2.84, 2.84, 0.50),
        uv["bronze_trim"],
        north=uv["chest_medallion"],
    ))

    # Clean forged steel back plate
    body.append(make_cube(
        (-4.45, 14.2, 2.05), (8.9, 8.2, 0.68),
        uv["helm_steel_plain"],
        south=uv["chest_back_plate"],
    ))

    # Volumetric Stepped 3D Dark Charcoal Wolf Fur Mantle (neck, upper chest & upper back)
    # 1. High raised rear wolf-fur collar ruff
    body.append(make_cube(
        (-4.95, 23.05, 1.25), (9.9, 2.5, 2.95),
        uv["wolf_fur_dark"],
        pivot=(0.0, 23.4, 2.75),
        rotation=(-12.0, 0.0, 0.0),
    ))
    # 2. Inner neck bolster ring wrapping base of helmet
    body.append(make_cube(
        (-4.55, 22.35, -2.55), (9.1, 1.45, 5.1),
        uv["wolf_fur_dark"],
    ))
    # 3. Broad stepped shoulder mantle shelf
    body.append(make_cube(
        (-6.35, 21.15, -0.1), (12.7, 2.85, 4.05),
        uv["wolf_fur_dark"],
    ))
    # 4. Cascading upper-back pelt tier draping onto cloak top
    body.append(make_cube(
        (-5.65, 19.25, 1.85), (11.3, 2.35, 2.65),
        uv["wolf_fur_dark"],
        pivot=(0.0, 21.4, 3.15),
        rotation=(8.0, 0.0, 0.0),
    ))
    # 5. Stepped outer back-pelt fur tufts + irregular shoulder/collar edge volume
    back_tuft_r = make_cube(
        (-5.55, 17.85, 2.45), (3.55, 2.15, 1.95),
        uv["wolf_fur_dark"],
        pivot=(-3.65, 19.9, 3.35),
        rotation=(11.0, 0.0, 7.0),
    )
    body.append(back_tuft_r)
    body.append(mirror_x_cube(back_tuft_r))
    # Irregular center-back shaggy pelt drop + staggered outer collar tufts
    body.append(make_cube(
        (-2.15, 18.25, 2.55), (4.1, 1.85, 1.85),
        uv["wolf_fur_dark"],
        pivot=(0.0, 20.0, 3.4),
        rotation=(12.0, 0.0, -4.0),
    ))
    collar_tuft_r = make_cube(
        (-6.65, 21.85, 0.45), (1.85, 2.35, 3.15),
        uv["wolf_fur_dark"],
        pivot=(-5.8, 23.0, 2.0),
        rotation=(-8.0, 12.0, 14.0),
    )
    body.append(collar_tuft_r)
    body.append(mirror_x_cube(collar_tuft_r))
    # 6. Asymmetric front wolf-fur lapels: thicker cascading drape on Right (-X), compact on Left (+X)
    body.append(make_cube(
        (-6.15, 20.5, -3.18), (4.35, 3.25, 3.78),
        uv["wolf_fur_dark"],
        pivot=(-4.0, 22.2, -1.3),
        rotation=(8.0, 10.0, -7.0),
    ))
    body.append(make_cube(
        (-5.35, 18.85, -3.15), (2.65, 2.05, 1.65),
        uv["wolf_fur_dark"],
        pivot=(-4.0, 20.8, -2.35),
        rotation=(6.0, 8.0, -10.0),
    ))
    body.append(make_cube(
        (2.05, 21.3, -2.95), (3.65, 2.5, 3.3),
        uv["wolf_fur_dark"],
        pivot=(3.9, 22.5, -1.3),
        rotation=(6.0, -8.0, 5.0),
    ))
    # Sober aged-bronze cloak clasp on left collarbone (+X)
    body.append(make_cube(
        (2.05, 20.55, -3.32), (1.65, 1.65, 0.56),
        uv["bronze_trim"],
        north=uv["nordic_brooch"],
        pivot=(2.88, 21.38, -3.04),
        rotation=(0.0, 0.0, 45.0),
    ))

    # Wide Dark Leather War Belt + Runic Bronze Buckle + 2-Layer Center Fauld
    body.append(make_cube(
        (-4.65, 11.95, -2.85), (9.3, 2.35, 5.7),
        uv["belt_leather"],
    ))
    body.append(make_cube(
        (-1.55, 11.8, -3.34), (3.1, 2.65, 0.64),
        uv["bronze_trim"],
        north=uv["belt_buckle"],
    ))
    # Layer 1 (under): longer leather battle tab
    body.append(make_cube(
        (-1.45, 7.85, -2.96), (2.9, 4.25, 0.44),
        uv["tasset_leather"],
        pivot=(0.0, 12.0, -2.72),
        rotation=(-6.0, 0.0, 0.0),
    ))
    # Layer 2 (over): beveled forged steel center fauld plate
    body.append(make_cube(
        (-1.35, 9.55, -3.28), (2.7, 2.65, 0.42),
        uv["tasset_steel"],
        pivot=(0.0, 12.0, -3.05),
        rotation=(-8.5, 0.0, 0.0),
    ))

    bones.append({
        "name": "armorBody",
        "pivot": [0, 24, 0],
        "cubes": body,
    })

    # =========================================================================
    # 2b. Epic Curved & Tattered Nordic Cloak — parented to armorBody
    # 3 smoothly curved/stepped planes in side profile (5.5° -> 12.5° -> 20.5°),
    # flaring wider toward a dramatically tattered hem, with sober aged-bronze
    # Norse emblem + subtle emissive core centered on the mid-back panel!
    # =========================================================================
    cloak_upper: list[dict[str, Any]] = [
        # Plane 1: Upper shoulder drape hanging from under wolf-fur mantle (5.5° tilt)
        make_cube(
            (-5.2, 15.2, 2.80), (10.4, 7.7, 0.70),
            uv["cloak_cloth"],
            pivot=(0.0, 22.8, 3.15),
            rotation=(5.5, 0.0, 0.0),
        ),
    ]
    cloak_wing_u_r = make_cube(
        (-6.05, 15.25, 2.60), (1.35, 7.45, 0.56),
        uv["cloak_cloth"],
        pivot=(-5.15, 22.8, 3.15),
        rotation=(5.5, 16.0, 3.0),
    )
    cloak_upper.append(cloak_wing_u_r)
    cloak_upper.append(mirror_x_cube(cloak_wing_u_r))

    bones.append({
        "name": "wolf_cloak_upper",
        "parent": "armorBody",
        "pivot": [0, 22.8, 3.15],
        "cubes": cloak_upper,
    })

    cloak_lower: list[dict[str, Any]] = [
        # Plane 2: Wider mid-back panel with centered aged-bronze Nordic emblem (12.5° tilt)
        make_cube(
            (-5.8, 9.2, 3.53), (11.6, 6.4, 0.66),
            uv["cloak_cloth"],
            south=uv["cloak_back_emblem"],
            pivot=(0.0, 15.4, 3.86),
            rotation=(12.5, 0.0, 0.0),
        ),
    ]
    cloak_wing_m_r = make_cube(
        (-6.75, 9.25, 3.35), (1.45, 6.2, 0.56),
        uv["cloak_cloth"],
        pivot=(-5.7, 15.4, 3.86),
        rotation=(12.5, 18.0, 4.0),
    )
    cloak_lower.append(cloak_wing_m_r)
    cloak_lower.append(mirror_x_cube(cloak_wing_m_r))

    # Plane 3: Widest sweeping lower cloak plane (20.5° curved billow in side profile)
    cloak_lower.append(make_cube(
        (-6.35, 5.65, 4.88), (12.7, 4.05, 0.60),
        uv["cloak_cloth"],
        pivot=(0.0, 9.5, 5.18),
        rotation=(20.5, 0.0, 0.0),
    ))
    # 5 Deeply Jagged, Asymmetric Battle-Torn Hem Strips (transparent tattered bottom 3-4px!)
    hem_tabs = [
        (-6.45, 2.95, 2.35, 3.05),
        (-3.95, 3.85, 2.25, 2.15),
        (-1.55, 2.55, 3.10, 3.45),
        ( 1.75, 3.70, 2.25, 2.30),
        ( 4.10, 3.15, 2.35, 2.85),
    ]
    for hx, hy, hw, hh in hem_tabs:
        cloak_lower.append(make_cube(
            (hx, hy, 4.90), (hw, hh, 0.50),
            uv["cloak_hem"],
            down=uv["transparent_px"],
            pivot=(0.0, 9.5, 5.18),
            rotation=(20.5, 0.0, 0.0),
        ))

    bones.append({
        "name": "wolf_cloak_lower",
        "parent": "wolf_cloak_upper",
        "pivot": [0, 15.4, 3.86],
        "cubes": cloak_lower,
    })

    # =========================================================================
    # 2c. armor_sparks — parented to armorBody, pivot [0, 23.5, 0]
    # Ultra-thin (0.05) 3D emissive lightning sparks crackling subtly above BOTH
    # asymmetric pauldrons (exact Thunderfang Axe technique).
    # =========================================================================
    sparks: list[dict[str, Any]] = [
        # Left heavy steel pauldron (+X): outer-top crackling arc + upper-front wisp
        make_spark_card(
            (9.45, 21.8, -2.55), (0.05, 4.5, 4.8),
            uv["spark_card_a"], uv["transparent_px"],
            thin_axis="x",
            pivot=(9.48, 24.05, -0.15),
            rotation=(-8.0, 18.0, -14.0),
        ),
        make_spark_card(
            (6.05, 23.65, -3.35), (4.2, 3.4, 0.05),
            uv["spark_card_b"], uv["transparent_px"],
            thin_axis="z",
            pivot=(8.15, 25.35, -3.32),
            rotation=(-10.0, -14.0, -6.0),
        ),
        # Right wolf-fur armored pauldron (-X): outer-lower steel arc + upper-back wisp
        make_spark_card(
            (-9.82, 19.3, -2.45), (0.05, 4.4, 4.7),
            uv["spark_card_b"], uv["transparent_px"],
            thin_axis="x",
            pivot=(-9.80, 21.5, -0.1),
            rotation=(10.0, -18.0, 15.0),
        ),
        make_spark_card(
            (-10.15, 23.1, 2.75), (4.2, 3.4, 0.05),
            uv["spark_card_a"], uv["transparent_px"],
            thin_axis="z",
            pivot=(-8.05, 24.8, 2.78),
            rotation=(10.0, 16.0, 8.0),
        ),
    ]
    bones.append({
        "name": "armor_sparks",
        "parent": "armorBody",
        "pivot": [0, 23.5, 0],
        "cubes": sparks,
    })

    # =========================================================================
    # 3. Asymmetric Heroic Pauldrons + Sculpted Vambraces
    #    - armorRightArm (pivot [-5, 22, 0], -X): armored steel pauldron wrapped
    #      partially by layered dark wolf fur + aged-bronze Nordic brooch.
    #    - armorLeftArm  (pivot [ 5, 22, 0], +X): massive 2-plate angled heavy
    #      steel pauldron with forged raised crest/ridge + branching 1px cracks.
    # =========================================================================
    def build_forearm_cubes(side: int) -> list[dict[str, Any]]:
        """Shared sleek upper-arm leather wrap, elbow cop & runic vambrace (built on -X, mirrored if +X)."""
        fa: list[dict[str, Any]] = [
            # Snug upper-arm leather wrap
            make_cube(
                (-8.18, 16.35, -2.18), (4.36, 2.45, 4.36),
                uv["arm_leather_wrap"],
            ),
            # Form-fitting forearm steel sleeve with bronze cuff rims & leather cross-straps
            make_cube(
                (-8.2, 12.1, -2.2), (4.38, 4.3, 4.4),
                uv["vambrace_sleeve"],
                east=uv["arm_leather_wrap"],
            ),
            # Beveled front steel bracer guard plate (breaks up flat front forearm silhouette)
            make_cube(
                (-7.65, 12.45, -2.46), (2.95, 3.55, 0.34),
                uv["boot_greave"],
                pivot=(-6.18, 14.2, -2.28),
                rotation=(-3.0, 0.0, 0.0),
            ),
            # Sculpted outer vambrace plate with crisp 1px glowing runic crack
            make_cube(
                (-8.44, 12.35, -1.75), (0.32, 3.85, 3.5),
                uv["helm_steel_plain"],
                west=uv["vambrace_plate"],
                east=uv["vambrace_plate"],
            ),
            # Beveled forged steel elbow cop (couter)
            make_cube(
                (-8.52, 15.85, -1.45), (0.48, 1.55, 2.9),
                uv["knee_guard"],
                pivot=(-8.2, 16.6, 0.0),
                rotation=(0.0, 0.0, 10.0),
            ),
        ]
        if side > 0:
            fa = [mirror_x_cube(c) for c in fa]
        return fa

    # --- RIGHT ARM (-X): Armored Steel Pauldron + Layered Wolf-Fur Wrap + Bronze Brooch ---
    right_arm: list[dict[str, Any]] = [
        # Heavy forged steel upper pauldron shell (with branching 1px cracks)
        make_cube(
            (-9.45, 20.4, -2.85), (5.35, 3.45, 5.7),
            uv["pauldron_side"],
            west=uv["pauldron_right_plate"],
            east=uv["pauldron_right_plate"],
            pivot=(-6.2, 23.4, 0.0),
            rotation=(0.0, 0.0, 13.0),
        ),
        # Lower angled steel pauldron lame (clearly exposes steel & branching lightning cracks!)
        make_cube(
            (-9.8, 17.95, -2.7), (4.05, 2.55, 5.4),
            uv["pauldron_side"],
            west=uv["pauldron_right_plate"],
            east=uv["pauldron_right_plate"],
            pivot=(-6.7, 20.8, 0.0),
            rotation=(0.0, 0.0, 18.0),
        ),
        # Volumetric 3D wolf-fur pelt draped over upper-top & inner right pauldron
        make_cube(
            (-8.85, 22.3, -3.15), (4.95, 2.35, 6.25),
            uv["wolf_fur_dark"],
            pivot=(-6.2, 23.4, 0.0),
            rotation=(0.0, 0.0, 11.0),
        ),
        # Cascading front-outer wolf-fur lock (mechón de piel de lobo) spilling over shoulder edge
        make_cube(
            (-9.85, 20.65, -3.05), (2.45, 2.35, 3.65),
            uv["wolf_fur_dark"],
            pivot=(-8.2, 22.9, -1.2),
            rotation=(6.0, 10.0, 15.0),
        ),
        # Rear wolf-fur pelt tail wrapping behind right shoulder
        make_cube(
            (-9.15, 20.25, 0.85), (2.6, 2.4, 2.45),
            uv["wolf_fur_dark"],
            pivot=(-7.8, 22.5, 2.0),
            rotation=(-6.0, -8.0, 14.0),
        ),
        # Prominent aged-bronze Nordic brooch pinning the wolf-fur pelt to the pauldron
        make_cube(
            (-8.55, 21.7, -3.58), (1.9, 1.9, 0.62),
            uv["bronze_trim"],
            north=uv["nordic_brooch"],
            pivot=(-7.6, 22.65, -3.27),
            rotation=(0.0, 14.0, 45.0),
        ),
    ]
    right_arm.extend(build_forearm_cubes(-1))

    bones.append({
        "name": "armorRightArm",
        "pivot": [-5, 22, 0],
        "cubes": right_arm,
    })

    # --- LEFT ARM (+X): Massive Heavy 2-Plate Angled Steel Pauldron + Forged Crest + Cracks ---
    left_arm: list[dict[str, Any]] = [
        # Dark charcoal wolf-fur under-pad peeking cleanly below the heavy steel rim
        make_cube(
            (4.0, 21.85, -2.65), (4.85, 2.25, 5.3),
            uv["wolf_fur_dark"],
        ),
        # Plate 1: Massive angled upper heavy steel pauldron + branching 1px electric cracks
        make_cube(
            (4.15, 20.3, -3.0), (5.6, 3.8, 6.0),
            uv["pauldron_side"],
            east=uv["pauldron_left_upper"],
            west=uv["pauldron_left_upper"],
            pivot=(6.2, 23.6, 0.0),
            rotation=(0.0, 0.0, -14.0),
        ),
        # Forged raised central ridge / crest keel crowning the heavy left pauldron
        make_cube(
            (5.1, 23.75, -0.82), (4.45, 1.45, 1.64),
            uv["pauldron_crest"],
            pivot=(6.2, 23.6, 0.0),
            rotation=(0.0, 0.0, -16.0),
        ),
        make_cube(
            (8.65, 23.15, -0.58), (1.65, 1.55, 1.16),
            uv["bronze_trim"],
            pivot=(6.2, 23.6, 0.0),
            rotation=(0.0, 0.0, -20.0),
        ),
        # Plate 2: Wide stepped lower angled steel pauldron lame + crack continuation
        make_cube(
            (5.8, 18.2, -2.75), (4.0, 2.45, 5.5),
            uv["pauldron_side"],
            east=uv["pauldron_left_lower"],
            west=uv["pauldron_left_lower"],
            pivot=(6.8, 21.0, 0.0),
            rotation=(0.0, 0.0, -19.0),
        ),
    ]
    left_arm.extend(build_forearm_cubes(+1))

    bones.append({
        "name": "armorLeftArm",
        "pivot": [5, 22, 0],
        "cubes": left_arm,
    })

    # =========================================================================
    # 4. armorRightLeg (pivot [-2, 12, 0]) & armorLeftLeg (pivot [2, 12, 0])
    # 2-layer combat skirt (beveled forged steel front/hip tassets over leather
    # straps and dark iron chainmail) + sculpted 3D poleyn knee guards.
    # =========================================================================
    def build_leg_cubes(side: int) -> list[dict[str, Any]]:
        leg: list[dict[str, Any]] = [
            # Under-layer: dark forged iron chainmail thigh & upper shin
            make_cube(
                (-4.25, 5.15, -2.25), (4.18, 6.95, 4.5),
                uv["chainmail_leg"],
            ),
            # Skirt Layer 1 (under): longer stitched leather front, side & rear combat strips
            make_cube(
                (-4.2, 7.55, -2.72), (3.65, 4.55, 0.46),
                uv["tasset_leather"],
                pivot=(-2.4, 12.0, -2.5),
                rotation=(-6.0, 0.0, 0.0),
            ),
            make_cube(
                (-4.58, 7.95, -2.35), (0.52, 4.1, 4.7),
                uv["tasset_leather"],
                pivot=(-4.25, 12.0, 0.0),
                rotation=(0.0, 0.0, 7.0),
            ),
            make_cube(
                (-4.15, 7.85, 2.24), (3.6, 4.25, 0.48),
                uv["tasset_leather"],
                pivot=(-2.4, 12.0, 2.48),
                rotation=(6.5, 0.0, 0.0),
            ),
            # Skirt Layer 2 (over): beveled forged steel front & stepped hip tasset plates
            make_cube(
                (-4.15, 9.15, -3.02), (3.55, 2.95, 0.48),
                uv["tasset_steel"],
                pivot=(-2.4, 12.0, -2.78),
                rotation=(-9.0, 0.0, 0.0),
            ),
            make_cube(
                (-4.95, 9.55, -2.42), (0.64, 2.55, 4.84),
                uv["tasset_steel"],
                pivot=(-4.4, 12.0, 0.0),
                rotation=(0.0, 0.0, 10.5),
            ),
            make_cube(
                (-5.15, 7.65, -2.22), (0.56, 2.25, 4.44),
                uv["tasset_steel"],
                pivot=(-4.6, 9.9, 0.0),
                rotation=(0.0, 0.0, 14.0),
            ),
            # Sculpted 3D Knee Guard (poleyn) + beveled outer knee wing
            make_cube(
                (-3.75, 5.45, -2.92), (3.15, 2.15, 0.66),
                uv["knee_guard"],
                pivot=(-2.18, 6.5, -2.55),
                rotation=(-8.0, 0.0, 0.0),
            ),
            make_cube(
                (-4.62, 5.75, -1.65), (0.48, 1.65, 2.35),
                uv["knee_guard"],
                pivot=(-4.3, 6.55, -0.5),
                rotation=(0.0, -8.0, 6.0),
            ),
        ]
        if side > 0:
            leg = [mirror_x_cube(c) for c in leg]
        return leg

    bones.append({
        "name": "armorRightLeg",
        "pivot": [-2, 12, 0],
        "cubes": build_leg_cubes(-1),
    })
    bones.append({
        "name": "armorLeftLeg",
        "pivot": [2, 12, 0],
        "cubes": build_leg_cubes(+1),
    })

    # =========================================================================
    # 5. armorRightBoot (pivot [-2, 12, 0]) & armorLeftBoot (pivot [2, 12, 0])
    # Defined armored shin greaves, dark wolf-fur boot cuffs, strapped leather
    # shafts, stepped steel sabaton toe caps, and outer runic ankle guards.
    # =========================================================================
    def build_boot_cubes(side: int) -> list[dict[str, Any]]:
        boot: list[dict[str, Any]] = [
            # Strapped leather & steel boot shaft
            make_cube(
                (-4.45, 0.85, -2.45), (4.38, 4.45, 4.9),
                uv["boot_shaft"],
            ),
            # Volumetric dark charcoal wolf-fur boot cuff
            make_cube(
                (-4.72, 4.85, -2.72), (4.68, 1.35, 5.44),
                uv["wolf_fur_cuff"],
            ),
            # Sculpted front forged-steel shin greave (greba frontal definida)
            make_cube(
                (-4.05, 1.45, -2.84), (3.55, 3.65, 0.56),
                uv["boot_greave"],
                pivot=(-2.25, 3.3, -2.55),
                rotation=(-4.0, 0.0, 0.0),
            ),
            # Heavy armored boot sole
            make_cube(
                (-4.62, 0.0, -3.32), (4.58, 0.85, 6.02),
                uv["boot_sole"],
            ),
            # Stepped forged-steel sabaton toe cap
            make_cube(
                (-4.42, 0.85, -3.3), (4.24, 1.42, 1.15),
                uv["boot_toe_steel"],
            ),
            make_cube(
                (-3.95, 1.95, -3.05), (3.3, 0.65, 0.85),
                uv["boot_toe_steel"],
                pivot=(-2.3, 2.25, -2.65),
                rotation=(14.0, 0.0, 0.0),
            ),
            # Outer ankle / calf steel greave plate with crisp 1px glowing runic vein
            make_cube(
                (-4.78, 1.45, -1.45), (0.42, 3.45, 2.9),
                uv["helm_steel_plain"],
                west=uv["boot_ankle_plate"],
                east=uv["boot_ankle_plate"],
            ),
        ]
        if side > 0:
            boot = [mirror_x_cube(c) for c in boot]
        return boot

    bones.append({
        "name": "armorRightBoot",
        "pivot": [-2, 12, 0],
        "cubes": build_boot_cubes(-1),
    })
    bones.append({
        "name": "armorLeftBoot",
        "pivot": [2, 12, 0],
        "cubes": build_boot_cubes(+1),
    })

    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.storm_jarl_armor",
                    "texture_width": TEX_W,
                    "texture_height": TEX_H,
                    "visible_bounds_width": 3.5,
                    "visible_bounds_height": 3.5,
                    "visible_bounds_offset": [0, 1.25, 0],
                },
                "bones": bones,
            }
        ],
    }


def build_animation() -> dict[str, Any]:
    """
    Valid GeckoLib 4 animation: gently sways the layered wolf cloak and subtly
    crackles the 3D shoulder armor_sparks sub-bone (never touching standard
    GeoArmorRenderer armor* limb bones).
    """
    return {
        "format_version": "1.8.0",
        "animations": {
            "animation.storm_jarl_armor.idle": {
                "loop": True,
                "animation_length": 4.0,
                "bones": {
                    "wolf_cloak_upper": {
                        "rotation": {
                            "0.0": {"post": [0.0, 0.0, 0.0], "lerp_mode": "catmullrom"},
                            "1.0": {"post": [2.0, 0.0, 0.7], "lerp_mode": "catmullrom"},
                            "2.0": {"post": [0.5, 0.0, -0.6], "lerp_mode": "catmullrom"},
                            "3.0": {"post": [2.2, 0.0, 0.5], "lerp_mode": "catmullrom"},
                            "4.0": {"post": [0.0, 0.0, 0.0], "lerp_mode": "catmullrom"},
                        }
                    },
                    "wolf_cloak_lower": {
                        "rotation": {
                            "0.0": {"post": [0.4, 0.0, 0.0], "lerp_mode": "catmullrom"},
                            "1.0": {"post": [3.5, 0.0, 1.2], "lerp_mode": "catmullrom"},
                            "2.0": {"post": [-0.6, 0.0, -1.0], "lerp_mode": "catmullrom"},
                            "3.0": {"post": [3.8, 0.0, 1.0], "lerp_mode": "catmullrom"},
                            "4.0": {"post": [0.4, 0.0, 0.0], "lerp_mode": "catmullrom"},
                        }
                    },
                    "armor_sparks": {
                        "position": {
                            "0.0": {"post": [0.0, 0.0, 0.0], "lerp_mode": "catmullrom"},
                            "0.8": {"post": [0.0, 0.22, 0.05], "lerp_mode": "catmullrom"},
                            "1.6": {"post": [0.05, -0.14, -0.05], "lerp_mode": "catmullrom"},
                            "2.5": {"post": [-0.05, 0.26, 0.04], "lerp_mode": "catmullrom"},
                            "3.3": {"post": [0.04, -0.10, -0.04], "lerp_mode": "catmullrom"},
                            "4.0": {"post": [0.0, 0.0, 0.0], "lerp_mode": "catmullrom"},
                        },
                        "rotation": {
                            "0.0": {"post": [0.0, 0.0, 0.0], "lerp_mode": "catmullrom"},
                            "1.0": {"post": [1.8, 2.2, -1.2], "lerp_mode": "catmullrom"},
                            "2.0": {"post": [-1.5, -2.0, 1.4], "lerp_mode": "catmullrom"},
                            "3.0": {"post": [1.6, 1.8, -1.0], "lerp_mode": "catmullrom"},
                            "4.0": {"post": [0.0, 0.0, 0.0], "lerp_mode": "catmullrom"},
                        },
                        "scale": {
                            "0.0": {"post": [1.0, 1.0, 1.0], "lerp_mode": "catmullrom"},
                            "0.6": {"post": [1.04, 1.05, 1.04], "lerp_mode": "catmullrom"},
                            "1.4": {"post": [0.95, 0.94, 0.95], "lerp_mode": "catmullrom"},
                            "2.2": {"post": [1.05, 1.06, 1.05], "lerp_mode": "catmullrom"},
                            "3.1": {"post": [0.96, 0.95, 0.96], "lerp_mode": "catmullrom"},
                            "4.0": {"post": [1.0, 1.0, 1.0], "lerp_mode": "catmullrom"},
                        },
                    },
                },
            }
        },
        "geckolib_format_version": 2,
    }


def main() -> None:
    GEO_OUT.parent.mkdir(parents=True, exist_ok=True)
    TEX_OUT.parent.mkdir(parents=True, exist_ok=True)
    ANIM_OUT.parent.mkdir(parents=True, exist_ok=True)

    cv, uv = paint_atlas()
    geo = build_geometry(uv)
    anim = build_animation()

    cv.base.save(TEX_OUT)
    cv.glow.save(GLOW_OUT)
    GEO_OUT.write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")
    ANIM_OUT.write_text(json.dumps(anim, indent=2) + "\n", encoding="utf-8")

    glow_data = list(cv.glow.get_flattened_data() if hasattr(cv.glow, "get_flattened_data") else cv.glow.getdata())
    emissive_px = sum(1 for _, _, _, a in glow_data if a > 0)
    transparent_px = len(glow_data) - emissive_px

    bones = geo["minecraft:geometry"][0]["bones"]
    total_cubes = 0
    print("Storm Jarl Armor generated successfully:")
    for b in bones:
        n = len(b.get("cubes", []))
        total_cubes += n
        print(f"  - {b['name']}: {n} cubes (pivot={b['pivot']})")
    print(f"Total cubes: {total_cubes}")
    print(f"Texture: {TEX_OUT.relative_to(ROOT)} ({TEX_W}x{TEX_H})")
    print(f"Glowmask: {GLOW_OUT.relative_to(ROOT)} (emissive={emissive_px}px, transparent={transparent_px}px)")
    print(f"Animation: {ANIM_OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
