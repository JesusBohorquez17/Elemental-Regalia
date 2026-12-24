#!/usr/bin/env python3
"""
Builds the AAA GeckoLib 4 geometry for Wind Ronin Armor:
  src/main/resources/assets/elemental_regalia/geo/armor/wind_ronin_armor.geo.json

Strictly follows GeckoLib 4 GeoArmorRenderer conventions (Fabric 1.21.4):
  - Uses standard GeoArmorRenderer root bones directly (no wrapper biped* parents):
      armorHead [0, 24, 0], armorBody [0, 24, 0],
      armorRightArm [-5, 22, 0], armorLeftArm [5, 22, 0],
      armorRightLeg & armorRightBoot [-2, 12, 0],
      armorLeftLeg & armorLeftBoot [2, 12, 0].
  - Continuous 30.0-deg conical bamboo kasa (12 radial sectors x 4 coplanar strips widened +0.2px
    to eliminate top seam slits, outer diameter 20.40px, dark inner bamboo ring, flush 30-deg amulet).
  - Diagonal cheek chin-straps (non-glowing) + 0.25px thin 3-segment cascading rear
    cyan ribbons (ribbon_left_1/2/3, ribbon_right_1/2/3) with bifurcated swallowtail tips.
  - +0.40px 3D reliefs on kimono V-neck overlapping lapels (migimae), wide sleeve cuffs, and obi knot.
  - 3 curved black-lacquered lamellar plates on sode_pauldron hugging the player's left shoulder (+X).
  - Full-volume katana_saya (1.40 x 1.80px at [-22, 6, 0] deg on the player's left hip +X) with clean
    horizontal UVs and aligned katana_hilt_in_saya with octagonal tsuba matching typhoon_whisper.
  - 4.5-deg flared hakama panels, split-toe white tabi, straw waraji sandals, and flat
    glowing cyan ofuda ankle talismans.
"""

from __future__ import annotations

import json
import math
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parent.parent
GEO_PATH = (
    ROOT
    / "src"
    / "main"
    / "resources"
    / "assets"
    / "elemental_regalia"
    / "geo"
    / "armor"
    / "wind_ronin_armor.geo.json"
)


def r4(val: float) -> float:
    out = round(float(val), 4)
    return 0.0 if abs(out) < 1e-9 else out


def box_faces(
    north: tuple[int, int, int, int],
    south: tuple[int, int, int, int] | None = None,
    east: tuple[int, int, int, int] | None = None,
    west: tuple[int, int, int, int] | None = None,
    up: tuple[int, int, int, int] | None = None,
    down: tuple[int, int, int, int] | None = None,
) -> dict[str, dict[str, list[int]]]:
    s = south or north
    e = east or north
    w = west or e
    u = up or north
    d = down or u
    return {
        "north": {"uv": [north[0], north[1]], "uv_size": [north[2], north[3]]},
        "south": {"uv": [s[0], s[1]], "uv_size": [s[2], s[3]]},
        "east": {"uv": [e[0], e[1]], "uv_size": [e[2], e[3]]},
        "west": {"uv": [w[0], w[1]], "uv_size": [w[2], w[3]]},
        "up": {"uv": [u[0], u[1]], "uv_size": [u[2], u[3]]},
        "down": {"uv": [d[0], d[1]], "uv_size": [d[2], d[3]]},
    }


def uniform_uv(u: int, v: int, w: int, h: int) -> dict[str, dict[str, list[int]]]:
    return box_faces((u, v, w, h))


def build_kasa_and_head_cubes() -> list[dict[str, Any]]:
    cubes: list[dict[str, Any]] = []

    # -------------------------------------------------------------------------
    # 1. Continuous 30.0-deg Conical Woven Bamboo Kasa
    #    Apex pivot: [0.0, 35.40, 0.0], outer radius R = 10.20px (diameter 20.40px),
    #    slant length S = 11.78px, panel thickness = 0.34px.
    # -------------------------------------------------------------------------
    apex_y = 35.40
    slope_deg = 30.0
    cos_slope = math.cos(math.radians(slope_deg))
    tan_half_sector = math.tan(math.radians(15.0))  # 12 sectors -> 30 deg per sector

    # 4 coplanar radial bands along local -Z (exact abutting s boundaries within each sector!)
    radial_bands = [
        (0.46, 3.30, 13, 6, 16, 4),
        (3.30, 6.12, 11, 10, 20, 4),
        (6.12, 8.95, 8, 16, 24, 4),
        (8.95, 11.78, 5, 22, 28, 4),
    ]
    sector_angles = [0, 30, 60, 90, 120, 150, 180, -150, -120, -90, -60, -30]

    for k, ry in enumerate(sector_angles):
        # Uniform y per sector so all 4 bands form one razor-flat plane; 0.004px parity stagger across neighbor sectors
        y_stagger = 0.004 * (k % 2)
        for j, (s_in, s_out, u0, uw, v0, vh) in enumerate(radial_bands):
            r_out = s_out * cos_slope
            # Widened +0.20px (from +0.04 to +0.24) to fully close radial seam slits between sectors
            width = 2.0 * r_out * tan_half_sector + 0.24
            thick = 0.34
            is_brim = j == len(radial_bands) - 1
            north_uv = (6, 30, 20, 2) if is_brim else (12, v0 + vh - 1, 8, 1)
            side_uv = (14, v0, 4, 1)
            # On 'up', v0 is near apex (-s_in) and v0+vh is near brim (-s_out).
            # On 'down', v0 maps to -s_out (outer brim) and v1 maps to -s_in (inner crown AO).
            down_uv = (u0, 96 + v0 + vh, uw, -vh)
            cubes.append({
                "origin": [r4(-width * 0.5), r4(apex_y - thick - y_stagger), r4(-s_out)],
                "size": [r4(width), thick, r4(s_out - s_in)],
                "pivot": [0.0, apex_y, 0.0],
                "rotation": [slope_deg, float(ry), 0.0],
                "uv": box_faces(
                    north=north_uv,
                    south=(u0, v0, uw, 1),
                    east=side_uv,
                    west=side_uv,
                    up=(u0, v0, uw, vh),
                    down=down_uv,
                ),
            })

    # Woven bamboo apex finial cap sealing r < 0.46px
    cubes.append({
        "origin": [-0.52, 35.10, -0.52],
        "size": [1.04, 0.36, 1.04],
        "uv": box_faces(
            north=(14, 15, 4, 2),
            up=(14, 14, 4, 4),
            down=(14, 110, 4, 4),
        ),
    })
    cubes.append({
        "origin": [-0.50, 35.095, -0.50],
        "size": [1.00, 0.36, 1.00],
        "pivot": [0.0, 35.28, 0.0],
        "rotation": [0.0, 45.0, 0.0],
        "uv": box_faces(
            north=(14, 15, 4, 2),
            up=(14, 14, 4, 4),
            down=(14, 110, 4, 4),
        ),
    })

    # -------------------------------------------------------------------------
    # 2. Dark Inner Bamboo Head-Ring & Crown Seal (prevents hollow gaps from below)
    # -------------------------------------------------------------------------
    ring_uv = uniform_uv(10, 106, 12, 4)
    # Front & Back bars
    cubes.append({
        "origin": [-4.32, 28.92, -4.32],
        "size": [8.64, 1.06, 0.38],
        "uv": ring_uv,
    })
    cubes.append({
        "origin": [-4.32, 28.92, 3.94],
        "size": [8.64, 1.06, 0.38],
        "uv": ring_uv,
    })
    # Left & Right bars (strictly between z = -3.94..3.94 so zero corner overlap)
    cubes.append({
        "origin": [-4.32, 28.92, -3.94],
        "size": [0.38, 1.06, 7.88],
        "uv": ring_uv,
    })
    cubes.append({
        "origin": [3.94, 28.92, -3.94],
        "size": [0.38, 1.06, 7.88],
        "uv": ring_uv,
    })
    # Inner dark bamboo crown seal sitting just above y=32.02 head top
    cubes.append({
        "origin": [-4.16, 29.98, -4.16],
        "size": [8.32, 2.18, 0.32],
        "uv": uniform_uv(11, 108, 10, 4),
    })
    cubes.append({
        "origin": [-4.16, 29.98, 3.84],
        "size": [8.32, 2.18, 0.32],
        "uv": uniform_uv(11, 108, 10, 4),
    })
    cubes.append({
        "origin": [-4.16, 29.98, -3.84],
        "size": [0.32, 2.18, 7.68],
        "uv": uniform_uv(11, 108, 10, 4),
    })
    cubes.append({
        "origin": [3.84, 29.98, -3.84],
        "size": [0.32, 2.18, 7.68],
        "uv": uniform_uv(11, 108, 10, 4),
    })
    cubes.append({
        "origin": [-4.12, 32.04, -4.12],
        "size": [8.24, 0.24, 8.24],
        "uv": uniform_uv(12, 108, 8, 8),
    })

    # -------------------------------------------------------------------------
    # 3. Stylized Frontal Amulet (exact 30.0-deg slope alignment on front panel)
    # -------------------------------------------------------------------------
    # Outer antique-gold beveled mount (non-glowing)
    cubes.append({
        "origin": [-0.90, 35.36, -11.38],
        "size": [1.80, 0.22, 1.84],
        "pivot": [0.0, apex_y, 0.0],
        "rotation": [slope_deg, 0.0, 0.0],
        "uv": box_faces(
            north=(32, 8, 10, 2),
            south=(32, 0, 10, 2),
            east=(32, 0, 10, 2),
            west=(32, 0, 10, 2),
            up=(32, 0, 10, 10),
            down=(32, 0, 10, 10),
        ),
    })
    # Inner burnished-gold raised bezel (non-glowing)
    cubes.append({
        "origin": [-0.70, 35.54, -11.18],
        "size": [1.40, 0.14, 1.44],
        "pivot": [0.0, apex_y, 0.0],
        "rotation": [slope_deg, 0.0, 0.0],
        "uv": box_faces(
            north=(33, 7, 8, 2),
            up=(33, 1, 8, 8),
            down=(33, 1, 8, 8),
        ),
    })
    # Center glowing cyan wind-jewel seal (isolated glowing UV [44..48, 2..6])
    cubes.append({
        "origin": [-0.38, 35.62, -10.86],
        "size": [0.76, 0.12, 0.80],
        "pivot": [0.0, apex_y, 0.0],
        "rotation": [slope_deg, 0.0, 0.0],
        "uv": uniform_uv(44, 2, 4, 4),
    })

    # -------------------------------------------------------------------------
    # 4. Diagonal Cheek Chin-Straps (non-glowing shaded turquoise silk cord)
    # -------------------------------------------------------------------------
    strap_uv = box_faces(
        north=(57, 17, 2, 12),
        south=(59, 17, 2, 12),
        east=(57, 17, 4, 12),
        west=(57, 17, 4, 12),
        up=(57, 17, 2, 2),
        down=(57, 27, 2, 2),
    )
    # Right cheek diagonal strap (-X, wearer's right)
    cubes.append({
        "origin": [-4.26, 23.42, -0.74],
        "size": [0.26, 5.72, 0.58],
        "pivot": [-4.16, 29.10, -0.45],
        "rotation": [-24.0, 0.0, -1.5],
        "uv": strap_uv,
    })
    # Left cheek diagonal strap (+X, wearer's left)
    cubes.append({
        "origin": [4.00, 23.42, -0.74],
        "size": [0.26, 5.72, 0.58],
        "pivot": [4.16, 29.10, -0.45],
        "rotation": [-24.0, 0.0, 1.5],
        "uv": strap_uv,
    })
    # Under-chin connecting cord + subtle center knot
    cubes.append({
        "origin": [-4.05, 23.66, -2.96],
        "size": [8.10, 0.26, 0.50],
        "uv": uniform_uv(56, 21, 6, 3),
    })
    cubes.append({
        "origin": [-0.44, 23.52, -3.02],
        "size": [0.88, 0.42, 0.60],
        "uv": uniform_uv(57, 23, 4, 4),
    })

    return cubes


def build_ribbon_chain(side: str) -> list[dict[str, Any]]:
    """
    Builds 3 chained cascading ribbon bones (0.25px thin, lengths 3.20 / 3.10 / 2.90px)
    with a bifurcated swallowtail tip, anchored cleanly into the rear kasa inner ring.
    side: 'left' (+X, player's left) or 'right' (-X, player's right)
    """
    sgn = 1.0 if side == "left" else -1.0
    x_piv = r4(1.45 * sgn)
    y_piv = 29.15

    # Isolated glowing ribbon UV island: u = 34..54, v = 16..24
    seg1_uv = box_faces(
        north=(34, 18, 6, 2),
        south=(38, 18, 6, 2),
        east=(34, 18, 7, 2),
        west=(34, 18, 7, 2),
        up=(34, 17, 7, 6),
        down=(34, 17, 7, 6),
    )
    seg2_uv = box_faces(
        north=(41, 18, 6, 2),
        south=(45, 18, 6, 2),
        east=(41, 18, 7, 2),
        west=(41, 18, 7, 2),
        up=(41, 17, 7, 6),
        down=(41, 17, 7, 6),
    )
    seg3_base_uv = box_faces(
        north=(48, 18, 4, 2),
        south=(49, 18, 4, 2),
        east=(48, 18, 3, 2),
        west=(48, 18, 3, 2),
        up=(48, 17, 3, 6),
        down=(48, 17, 3, 6),
    )
    prong_outer_uv = box_faces(
        north=(51, 17, 3, 2),
        south=(52, 17, 3, 2),
        east=(50, 17, 4, 2),
        west=(50, 17, 4, 2),
        up=(50, 17, 4, 2),
        down=(50, 17, 4, 2),
    )
    prong_inner_uv = box_faces(
        north=(51, 21, 3, 2),
        south=(52, 21, 3, 2),
        east=(50, 21, 4, 2),
        west=(50, 21, 4, 2),
        up=(50, 21, 4, 2),
        down=(50, 21, 4, 2),
    )

    b1 = f"ribbon_{side}_1"
    b2 = f"ribbon_{side}_2"
    b3 = f"ribbon_{side}_3"

    # Outer vs inner swallowtail prongs (distinct V-notch fork)
    if side == "left":
        outer_x0, outer_piv_x, outer_ry = 1.59, 1.81, 7.0
        inner_x0, inner_piv_x, inner_ry = 0.87, 1.09, -7.0
    else:
        outer_x0, outer_piv_x, outer_ry = -2.03, -1.81, -7.0
        inner_x0, inner_piv_x, inner_ry = -1.31, -1.09, 7.0

    return [
        {
            "name": b1,
            "parent": "armorHead",
            "pivot": [x_piv, y_piv, 4.15],
            "rotation": [-21.0, r4(14.0 * sgn), r4(-4.0 * sgn)],
            "cubes": [
                {
                    "origin": [r4(x_piv - 0.65), r4(y_piv - 0.125), 4.02],
                    "size": [1.30, 0.25, 3.33],  # 3.20px visible from 4.15 -> 7.35
                    "uv": seg1_uv,
                }
            ],
        },
        {
            "name": b2,
            "parent": b1,
            "pivot": [x_piv, y_piv, 7.30],
            "rotation": [-5.0, r4(8.0 * sgn), r4(5.0 * sgn)],
            "cubes": [
                {
                    "origin": [r4(x_piv - 0.61), r4(y_piv - 0.120), 7.22],
                    "size": [1.22, 0.24, 3.18],  # 3.10px segment -> 10.40
                    "uv": seg2_uv,
                }
            ],
        },
        {
            "name": b3,
            "parent": b2,
            "pivot": [x_piv, y_piv, 10.35],
            "rotation": [14.0, r4(5.0 * sgn), r4(-3.0 * sgn)],
            "cubes": [
                # Solid base of segment 3 (1.45px)
                {
                    "origin": [r4(x_piv - 0.58), r4(y_piv - 0.115), 10.28],
                    "size": [1.16, 0.23, 1.50],
                    "uv": seg3_base_uv,
                },
                # Bifurcated swallowtail outer prong (brings segment 3 to 2.90px)
                {
                    "origin": [r4(outer_x0), r4(y_piv - 0.112), 11.72],
                    "size": [0.44, 0.224, 1.53],
                    "pivot": [r4(outer_piv_x), y_piv, 11.75],
                    "rotation": [0.0, outer_ry, 0.0],
                    "uv": prong_outer_uv,
                },
                # Bifurcated swallowtail inner prong
                {
                    "origin": [r4(inner_x0), r4(y_piv - 0.112), 11.72],
                    "size": [0.44, 0.224, 1.38],
                    "pivot": [r4(inner_piv_x), y_piv, 11.75],
                    "rotation": [0.0, inner_ry, 0.0],
                    "uv": prong_inner_uv,
                },
            ],
        },
    ]


def build_body_and_saya_bones() -> list[dict[str, Any]]:
    body_cubes: list[dict[str, Any]] = [
        # 1. Base Kimono Jacket Torso
        {
            "origin": [-4.28, 12.00, -2.28],
            "size": [8.56, 12.12, 4.56],
            "uv": box_faces(
                north=(0, 32, 16, 24),
                south=(16, 32, 16, 24),
                east=(32, 32, 8, 24),
                west=(40, 32, 8, 24),  # Dedicated left torso side with sode/saya AO
                up=(2, 32, 12, 4),
                down=(2, 52, 12, 4),
            ),
        },
        # 2. +0.40px 3D Relief Back Collar Band (symmetric horizontal white juban top edge + indigo collar)
        {
            "origin": [-2.88, 22.90, 2.24],
            "size": [5.76, 1.22, 0.44],
            "uv": box_faces(
                south=(96, 60, 12, -3),
                north=(96, 60, 12, -3),
                east=(98, 60, 2, -3),
                west=(98, 60, 2, -3),
                up=(96, 59, 12, 1),
                down=(96, 57, 12, 1),
            ),
        },
        # 3. +0.26px 3D Inner White Juban V-Collar (left +X & right -X recessed under outer indigo lapels)
        {
            "origin": [1.62, 18.88, -2.54],
            "size": [0.74, 5.05, 0.30],
            "pivot": [2.08, 23.92, -2.39],
            "rotation": [0.0, 0.0, 21.5],
            "uv": uniform_uv(96, 38, 4, 12),
        },
        {
            "origin": [-2.36, 18.88, -2.52],
            "size": [0.74, 5.05, 0.28],
            "pivot": [-2.08, 23.92, -2.38],
            "rotation": [0.0, 0.0, -21.5],
            "uv": uniform_uv(96, 38, 4, 12),
        },
        # 4. +0.40px 3D Outer Indigo Kimono Lapels in "V" (traditional left-over-right migimae)
        #    Wearer's right lapel (-X, tucked 0.03px behind wearer's left lapel)
        {
            "origin": [-3.04, 17.55, -2.65],
            "size": [1.02, 6.42, 0.39],
            "pivot": [-2.72, 23.96, -2.45],
            "rotation": [0.0, 0.0, -23.0],
            "uv": box_faces(
                north=(108, 38, -4, 14),
                south=(106, 38, 4, 14),
                east=(108, 38, 2, 14),
                west=(104, 38, 2, 14),
                up=(104, 38, 4, 2),
                down=(104, 50, 4, 2),
            ),
        },
        #    Wearer's left lapel (+X, crosses diagonally over V-center down toward obi; reaches z = -2.68 = +0.40px!)
        {
            "origin": [2.00, 14.90, -2.68],
            "size": [1.06, 9.08, 0.42],
            "pivot": [2.72, 23.96, -2.47],
            "rotation": [0.0, 0.0, 24.5],
            "uv": box_faces(
                north=(104, 38, 4, 16),
                south=(106, 38, 4, 16),
                east=(104, 38, 2, 16),
                west=(108, 38, 2, 16),
                up=(104, 38, 4, 2),
                down=(104, 52, 4, 2),
            ),
        },
        # 5. Golden Chest Clasp on wearer's left chest (+X)
        {
            "origin": [1.88, 19.35, -2.64],
            "size": [0.84, 1.30, 0.38],
            "uv": uniform_uv(114, 36, 4, 6),
        },
        # 6. Turquoise Wind-Swirl Obi Sash Belt
        {
            "origin": [-4.52, 12.15, -2.52],
            "size": [9.04, 2.85, 5.04],
            "uv": box_faces(
                north=(48, 32, 18, 8),
                south=(66, 32, 18, 8),
                east=(56, 32, 10, 8),
                west=(56, 32, 10, 8),
                up=(48, 32, 16, 2),
                down=(48, 39, 16, 1),
            ),
        },
        # 7. +0.40px 3D Sculpted Front Obi Knot (protrudes from -2.52 out to -2.92 = +0.40px!)
        {
            "origin": [-1.95, 12.62, -2.92],
            "size": [2.25, 1.78, 0.42],
            "uv": box_faces(
                north=(48, 42, 12, 8),
                south=(48, 42, 12, 8),
                east=(48, 42, 2, 8),
                west=(58, 42, 2, 8),
                up=(48, 42, 12, 2),
                down=(48, 48, 12, 2),
            ),
        },
        # 8. Layered Hanging Obi Sash Tails (staggered in Z so zero Z-fighting)
        {
            "origin": [-1.60, 8.95, -2.86],
            "size": [1.72, 3.85, 0.32],
            "pivot": [-0.74, 12.75, -2.70],
            "rotation": [-5.5, 0.0, -4.5],
            "uv": box_faces(
                north=(88, 32, 8, 14),
                south=(88, 32, 8, 14),
                east=(88, 32, 2, 14),
                west=(94, 32, 2, 14),
                up=(88, 32, 8, 2),
                down=(88, 44, 8, 2),
            ),
        },
        {
            "origin": [-2.02, 9.55, -2.74],
            "size": [1.34, 3.20, 0.26],
            "pivot": [-1.35, 12.75, -2.61],
            "rotation": [-3.5, 0.0, 5.5],
            "uv": box_faces(
                north=(88, 32, 6, 12),
                south=(88, 32, 6, 12),
                east=(88, 32, 2, 12),
                west=(94, 32, 2, 12),
                up=(88, 32, 6, 2),
                down=(88, 42, 6, 2),
            ),
        },
        # 9. Left-hip Obi Kurikata Suspension Loop (bridges obi x=+4.52 cleanly to katana_saya x=+4.80)
        {
            "origin": [4.48, 11.95, -1.25],
            "size": [0.34, 1.25, 1.10],
            "uv": uniform_uv(96, 10, 6, 6),
        },
    ]

    # -------------------------------------------------------------------------
    # katana_saya (1.40 x 1.80px cross-section at [-22, 6, 0] deg on wearer's LEFT hip +X)
    # Clean horizontal 30x6 side UVs + disjoint/stepped cross-sections -> ZERO Z-fighting!
    # -------------------------------------------------------------------------
    gold_collar_uv = box_faces(
        north=(110, 10, 6, 8),
        south=(110, 10, 6, 8),
        east=(110, 10, 8, 8),
        west=(110, 10, 8, 8),
        up=(110, 10, 6, 6),
        down=(116, 10, 6, 6),
    )
    saya_cubes: list[dict[str, Any]] = [
        # Koiguchi golden scabbard mouth (z = -2.25 .. -1.45, 1.52 x 1.90px)
        {
            "origin": [4.74, 10.95, -2.25],
            "size": [1.52, 1.90, 0.80],
            "uv": gold_collar_uv,
        },
        # Upper lacquered scabbard body (z = -1.45 .. 4.75, EXACT 1.40 x 1.80px volume!)
        {
            "origin": [4.80, 11.00, -1.45],
            "size": [1.40, 1.80, 6.20],
            "uv": box_faces(
                north=(96, 2, 4, 6),
                south=(110, 2, 4, 6),
                east=(96, 2, 15, 6),
                west=(96, 2, 15, 6),
                up=(96, 2, 15, 2),
                down=(96, 6, 15, 2),
            ),
        },
        # 3D Braided Turquoise Sageo Cord Band (z = -0.15 .. 1.25, 1.54 x 1.94px relief)
        {
            "origin": [4.73, 10.93, -0.15],
            "size": [1.54, 1.94, 1.40],
            "uv": uniform_uv(96, 10, 10, 6),
        },
        # Lower gently-curved (sori +2.5 deg) lacquered scabbard body (1.36 x 1.76px nested cleanly)
        {
            "origin": [4.82, 11.02, 4.60],
            "size": [1.36, 1.76, 6.20],
            "pivot": [5.50, 11.90, 4.75],
            "rotation": [2.5, 0.0, 0.0],
            "uv": box_faces(
                north=(111, 2, 4, 6),
                south=(122, 2, 4, 6),
                east=(111, 2, 15, 6),
                west=(111, 2, 15, 6),
                up=(111, 2, 15, 2),
                down=(111, 6, 15, 2),
            ),
        },
        # Kojiri golden scabbard chape end-cap (z = 10.80 .. 11.65)
        {
            "origin": [4.78, 10.98, 10.80],
            "size": [1.44, 1.84, 0.85],
            "pivot": [5.50, 11.90, 4.75],
            "rotation": [2.5, 0.0, 0.0],
            "uv": gold_collar_uv,
        },
    ]

    # -------------------------------------------------------------------------
    # katana_hilt_in_saya (Dynamic bone toggled by WindRoninArmorRenderer!)
    # Styled identically to typhoon_whisper: octagonal golden tsuba + sky-blue wrapped tsuka
    # -------------------------------------------------------------------------
    tsuba_plank_face = box_faces(
        north=(96, 18, 5, 12),
        south=(96, 18, 5, 12),
        east=(102, 18, 3, 12),
        west=(102, 18, 3, 12),
        up=(102, 18, 5, 3),
        down=(102, 27, 5, 3),
    )
    hilt_cubes: list[dict[str, Any]] = [
        # Seppa golden washer (z = -2.93 .. -2.25)
        {
            "origin": [4.90, 11.15, -2.93],
            "size": [1.20, 1.50, 0.68],
            "uv": gold_collar_uv,
        },
        # Octagonal Golden Tsuba (4 planks rotated around Z at [+5.50, 11.90, -2.58], staggered in Z!)
        {
            "origin": [4.90, 10.44, -2.870],
            "size": [1.20, 2.92, 0.580],
            "uv": tsuba_plank_face,
        },
        {
            "origin": [4.90, 10.44, -2.867],
            "size": [1.20, 2.92, 0.574],
            "pivot": [5.50, 11.90, -2.58],
            "rotation": [0.0, 0.0, 90.0],
            "uv": tsuba_plank_face,
        },
        {
            "origin": [4.90, 10.44, -2.864],
            "size": [1.20, 2.92, 0.568],
            "pivot": [5.50, 11.90, -2.58],
            "rotation": [0.0, 0.0, 45.0],
            "uv": tsuba_plank_face,
        },
        {
            "origin": [4.90, 10.44, -2.861],
            "size": [1.20, 2.92, 0.562],
            "pivot": [5.50, 11.90, -2.58],
            "rotation": [0.0, 0.0, -45.0],
            "uv": tsuba_plank_face,
        },
        # Fuchi golden hilt collar (z = -3.65 .. -2.93)
        {
            "origin": [4.92, 11.13, -3.65],
            "size": [1.16, 1.54, 0.72],
            "uv": gold_collar_uv,
        },
        # Sky-blue diamond-wrapped Tsuka handle (z = -7.90 .. -3.65 -> 4.25px length)
        {
            "origin": [4.97, 11.18, -7.90],
            "size": [1.06, 1.44, 4.25],
            "uv": box_faces(
                north=(110, 20, 4, 6),
                south=(110, 20, 4, 6),
                east=(110, 20, 16, 6),
                west=(110, 20, 16, 6),
                up=(110, 26, 16, 2),
                down=(110, 26, 16, 2),
            ),
        },
        # Beveled golden Kashira pommel cap (z = -8.64 .. -7.90) + end bevel
        {
            "origin": [4.91, 11.12, -8.64],
            "size": [1.18, 1.56, 0.74],
            "uv": gold_collar_uv,
        },
        {
            "origin": [5.01, 11.22, -8.78],
            "size": [0.98, 1.36, 0.14],
            "uv": gold_collar_uv,
        },
    ]

    return [
        {
            "name": "armorBody",
            "pivot": [0, 24, 0],
            "cubes": body_cubes,
        },
        {
            "name": "katana_saya",
            "parent": "armorBody",
            "pivot": [5.50, 11.90, -0.70],
            "rotation": [-22.0, 6.0, 0.0],
            "cubes": saya_cubes,
        },
        {
            "name": "katana_hilt_in_saya",
            "parent": "katana_saya",
            "pivot": [5.50, 11.90, -2.05],
            "cubes": hilt_cubes,
        },
    ]


def build_arm_bones() -> list[dict[str, Any]]:
    sleeve_uv = box_faces(
        north=(64, 16, 10, 14),
        south=(64, 16, 10, 14),
        east=(64, 16, 10, 14),
        west=(64, 16, 10, 14),
        up=(66, 16, 8, 8),
        down=(66, 26, 8, 4),
    )
    # +0.40px 3D raised kimono sleeve cuff UV
    cuff_uv = box_faces(
        north=(96, 56, 12, 4),
        south=(96, 56, 12, 4),
        east=(96, 56, 12, 4),
        west=(96, 56, 12, 4),
        up=(96, 56, 12, 2),
        down=(96, 60, 12, 2),
    )
    bandage_uv = box_faces(
        north=(80, 16, 10, 12),
        south=(80, 16, 10, 12),
        east=(80, 16, 10, 12),
        west=(80, 16, 10, 12),
        up=(82, 16, 8, 6),
        down=(82, 26, 8, 4),
    )
    wrist_guard_uv = uniform_uv(80, 28, 12, 4)

    # Player's RIGHT arm (-X, pivot [-5, 22, 0], holds katana)
    right_arm_cubes: list[dict[str, Any]] = [
        # Upper wide kimono sleeve
        {
            "origin": [-8.34, 17.95, -2.36],
            "size": [4.60, 6.25, 4.72],
            "uv": sleeve_uv,
        },
        # +0.40px 3D raised sleeve cuff border (5.40 x 0.96 x 5.52px -> +0.40px all around!)
        {
            "origin": [-8.74, 17.30, -2.76],
            "size": [5.40, 0.96, 5.52],
            "uv": cuff_uv,
        },
        # Forearm white cloth bandages (ends at y=13.75 freeing player hands)
        {
            "origin": [-8.18, 13.75, -2.20],
            "size": [4.32, 3.60, 4.40],
            "uv": bandage_uv,
        },
        # Subtle 3D wrist trim cuff (non-glowing)
        {
            "origin": [-8.28, 13.72, -2.30],
            "size": [4.52, 0.76, 4.60],
            "uv": wrist_guard_uv,
        },
    ]

    # Player's LEFT arm (+X, pivot [+5, 22, 0], carries sode_pauldron)
    left_arm_cubes: list[dict[str, Any]] = [
        {
            "origin": [3.74, 17.95, -2.36],
            "size": [4.60, 6.25, 4.72],
            "uv": sleeve_uv,
        },
        # +0.40px 3D raised sleeve cuff border
        {
            "origin": [3.34, 17.30, -2.76],
            "size": [5.40, 0.96, 5.52],
            "uv": cuff_uv,
        },
        {
            "origin": [3.86, 13.75, -2.20],
            "size": [4.32, 3.60, 4.40],
            "uv": bandage_uv,
        },
        {
            "origin": [3.76, 13.72, -2.30],
            "size": [4.52, 0.76, 4.60],
            "uv": wrist_guard_uv,
        },
        # Dark silk cord strap tying sode_pauldron around upper left sleeve
        {
            "origin": [3.70, 20.05, -2.44],
            "size": [4.72, 0.46, 4.88],
            "uv": uniform_uv(66, 6, 12, 2),
        },
    ]

    # -------------------------------------------------------------------------
    # sode_pauldron on armorLeftArm (+X): 3 Curved Black-Lacquered Plates
    # Each plate has a central body + front/back angled bevel wings (±12 deg Y)
    # -------------------------------------------------------------------------
    plate1_uv = box_faces(
        north=(64, 0, 4, 8),
        south=(64, 0, 4, 8),
        east=(64, 0, 14, 8),
        west=(64, 0, 14, 8),
        up=(64, 0, 14, 6),
        down=(64, 6, 14, 2),
    )
    plate2_uv = box_faces(
        north=(80, 0, 3, 8),
        south=(80, 0, 3, 8),
        east=(80, 0, 14, 8),
        west=(80, 0, 14, 8),
        up=(80, 0, 4, 2),
        down=(80, 6, 4, 2),
    )
    plate3_uv = box_faces(
        north=(64, 8, 3, 8),
        south=(64, 8, 3, 8),
        east=(64, 8, 14, 8),
        west=(64, 8, 14, 8),
        up=(64, 8, 4, 2),
        down=(64, 14, 4, 2),
    )

    sode_cubes: list[dict[str, Any]] = [
        # Top curved shoulder arch strap hugging top of left shoulder (+9 deg slopes +X edge down)
        {
            "origin": [4.63, 23.82, -2.56],
            "size": [3.85, 0.56, 5.12],
            "pivot": [6.50, 24.10, 0.0],
            "rotation": [0.0, 0.0, 9.0],
            "uv": plate1_uv,
        },
        # Plate 1 (Upper curved black-lacquered lamellar plate flaring outward on +X at -16 deg)
        {
            "origin": [8.18, 21.85, -1.48],
            "size": [0.58, 2.38, 2.96],
            "pivot": [8.48, 24.05, 0.0],
            "rotation": [0.0, 0.0, -16.0],
            "uv": plate1_uv,
        },
        {
            "origin": [8.18, 21.83, -2.62],
            "size": [0.56, 2.34, 1.26],
            "pivot": [8.48, 23.00, -1.40],
            "rotation": [0.0, 12.0, -16.0],
            "uv": plate1_uv,
        },
        {
            "origin": [8.18, 21.83, 1.36],
            "size": [0.56, 2.34, 1.26],
            "pivot": [8.48, 23.00, 1.40],
            "rotation": [0.0, -12.0, -16.0],
            "uv": plate1_uv,
        },
        # Plate 2 (Middle curved black-lacquered plate tucked under Plate 1 at -11 deg)
        {
            "origin": [8.30, 19.80, -1.44],
            "size": [0.56, 2.32, 2.88],
            "pivot": [8.58, 22.02, 0.0],
            "rotation": [0.0, 0.0, -11.0],
            "uv": plate2_uv,
        },
        {
            "origin": [8.30, 19.78, -2.54],
            "size": [0.54, 2.28, 1.22],
            "pivot": [8.58, 20.92, -1.36],
            "rotation": [0.0, 12.0, -11.0],
            "uv": plate2_uv,
        },
        {
            "origin": [8.30, 19.78, 1.32],
            "size": [0.54, 2.28, 1.22],
            "pivot": [8.58, 20.92, 1.36],
            "rotation": [0.0, -12.0, -11.0],
            "uv": plate2_uv,
        },
        # Plate 3 (Lower curved black-lacquered plate tucked under Plate 2 at -6 deg)
        {
            "origin": [8.40, 17.78, -1.38],
            "size": [0.54, 2.24, 2.76],
            "pivot": [8.66, 19.92, 0.0],
            "rotation": [0.0, 0.0, -6.0],
            "uv": plate3_uv,
        },
        {
            "origin": [8.40, 17.76, -2.44],
            "size": [0.52, 2.20, 1.18],
            "pivot": [8.66, 18.86, -1.30],
            "rotation": [0.0, 12.0, -6.0],
            "uv": plate3_uv,
        },
        {
            "origin": [8.40, 17.76, 1.26],
            "size": [0.52, 2.20, 1.18],
            "pivot": [8.66, 18.86, 1.30],
            "rotation": [0.0, -12.0, -6.0],
            "uv": plate3_uv,
        },
    ]

    return [
        {
            "name": "armorRightArm",
            "pivot": [-5, 22, 0],
            "cubes": right_arm_cubes,
        },
        {
            "name": "armorLeftArm",
            "pivot": [5, 22, 0],
            "cubes": left_arm_cubes,
        },
        {
            "name": "sode_pauldron",
            "parent": "armorLeftArm",
            "pivot": [6.2, 23.8, 0],
            "cubes": sode_cubes,
        },
    ]


def build_single_leg_and_boot(side: str) -> tuple[list[dict[str, Any]], list[dict[str, Any]]]:
    """
    Builds 4.5-deg flared hakama panels + 3-plate kusazuri tasset + split-toe tabi
    + woven waraji sandal + flat glowing cyan ofuda talisman for 'left' (+X) or 'right' (-X).
    """
    is_left = side == "left"
    # Strictly disjoint across X=0 (+/-0.04 gap) so left (+X) & right (-X) legs NEVER Z-fight!
    x_in = 0.04 if is_left else -0.04
    w_leg = 4.40
    x0 = r4(x_in) if is_left else r4(x_in - w_leg)

    front_panel_uv = box_faces(
        north=(16, 64, 16, 32) if is_left else (0, 64, 16, 32),
        south=(0, 64, 16, 32),
        east=(32, 64, 4, 32),
        west=(32, 64, 4, 32),
        up=(0, 64, 16, 4),
        down=(0, 92, 16, 4),
    )
    back_panel_uv = box_faces(
        south=(0, 64, 16, 32) if is_left else (16, 64, 16, 32),
        north=(16, 64, 16, 32),
        east=(32, 64, 4, 32),
        west=(32, 64, 4, 32),
        up=(16, 64, 16, 4),
        down=(16, 92, 16, 4),
    )
    side_panel_uv = box_faces(
        east=(32, 64, 16, 32),
        west=(32, 64, 16, 32),
        north=(32, 64, 4, 32),
        south=(44, 64, 4, 32),
        up=(32, 64, 4, 16),
        down=(32, 92, 4, 4),
    )

    outer_x_origin = r4(3.98 if is_left else -4.46)
    outer_x_piv = r4(4.36 if is_left else -4.36)
    # In GeckoLib (Rz(-rz) in .geo space), negative rz flares hanging bottom toward +X (left),
    # positive rz flares hanging bottom toward -X (right).
    outer_rz = -4.5 if is_left else 4.5

    # Kusazuri 3 small overlapping black-lacquered thigh plates (kept inside |x| <= 4.70 so left clears saya!)
    kus_uv = uniform_uv(80, 8, 14, 8)
    kus_x = r4(4.18 if is_left else -4.62)
    kus_piv_x = r4(4.38 if is_left else -4.38)
    kus_rz = -5.5 if is_left else 5.5

    leg_cubes: list[dict[str, Any]] = [
        # Inner core sealing upper hip & lower flared hem interior
        {
            "origin": [r4(x0 + 0.08), 3.25, -2.22],
            "size": [r4(w_leg - 0.16), 8.75, 4.44],
            "uv": box_faces(
                north=(0, 64, 16, 32),
                south=(16, 64, 16, 32),
                east=(32, 64, 16, 32),
                west=(32, 64, 16, 32),
                up=(2, 64, 12, 12),
                down=(2, 90, 12, 6),
            ),
        },
        # Front 4.5-deg flared hakama panel (rx = -4.5 flares outward toward -Z at bottom)
        {
            "origin": [x0, 3.20, -2.38],
            "size": [w_leg, 8.45, 0.48],
            "pivot": [r4(x0 + w_leg * 0.5), 11.60, -2.14],
            "rotation": [-4.5, 0.0, 0.0],
            "uv": front_panel_uv,
        },
        # Back 4.5-deg flared hakama panel (rx = +4.5 flares outward toward +Z at bottom)
        {
            "origin": [x0, 3.20, 1.90],
            "size": [w_leg, 8.45, 0.48],
            "pivot": [r4(x0 + w_leg * 0.5), 11.60, 2.14],
            "rotation": [4.5, 0.0, 0.0],
            "uv": back_panel_uv,
        },
        # Outer side 4.5-deg flared hakama panel (z inset by 0.06px so corners never Z-fight)
        {
            "origin": [outer_x_origin, 3.22, -2.22],
            "size": [0.48, 8.38, 4.44],
            "pivot": [outer_x_piv, 11.55, 0.0],
            "rotation": [0.0, 0.0, outer_rz],
            "uv": side_panel_uv,
        },
        # 3-plate Kusazuri waist/thigh tasset
        {
            "origin": [kus_x, 10.55, -1.95],
            "size": [0.44, 1.35, 3.90],
            "pivot": [kus_piv_x, 11.88, 0.0],
            "rotation": [0.0, 0.0, kus_rz],
            "uv": kus_uv,
        },
        {
            "origin": [kus_x, 9.35, -1.88],
            "size": [0.44, 1.32, 3.76],
            "pivot": [kus_piv_x, 10.62, 0.0],
            "rotation": [0.0, 0.0, r4(kus_rz * 0.85)],
            "uv": kus_uv,
        },
        {
            "origin": [kus_x, 8.18, -1.80],
            "size": [0.44, 1.28, 3.60],
            "pivot": [kus_piv_x, 9.42, 0.0],
            "rotation": [0.0, 0.0, r4(kus_rz * 0.70)],
            "uv": kus_uv,
        },
    ]

    # -------------------------------------------------------------------------
    # Boot: Woven Straw Waraji + Split-Toe White Tabi + Ankle Wrap + Cyan Ofuda
    # -------------------------------------------------------------------------
    bx0 = r4(0.04 if is_left else -4.42)
    bw = 4.38

    # Split-toe layout: inner big toe sits near X=0, outer 4-toe sits toward outer side
    if is_left:
        # Left foot (+X): inner big toe near 0, outer toes on +X
        inner_toe_x, inner_toe_w = 0.12, 1.66
        cleft_thong_x = 1.80
        outer_toe_x, outer_toe_w = 2.10, 2.22
        ofuda_side_x, ofuda_side_piv_x, ofuda_rz = 4.38, 4.40, -6.5
        ofuda_front_x = 3.34
    else:
        # Right foot (-X): outer toes on -X, inner big toe near 0
        outer_toe_x, outer_toe_w = -4.32, 2.22
        cleft_thong_x = -2.08
        inner_toe_x, inner_toe_w = -1.78, 1.66
        ofuda_side_x, ofuda_side_piv_x, ofuda_rz = -4.56, -4.40, 6.5
        ofuda_front_x = -4.18

    tabi_uv = box_faces(
        north=(48, 66, 12, 12),
        south=(50, 66, 12, 12),
        east=(48, 66, 14, 12),
        west=(48, 66, 14, 12),
        up=(50, 66, 12, 12),
        down=(50, 74, 12, 4),
    )
    waraji_sole_uv = box_faces(
        north=(48, 84, 14, 3),
        south=(48, 84, 14, 3),
        east=(48, 84, 16, 3),
        west=(48, 84, 16, 3),
        up=(48, 80, 14, 16),
        down=(62, 80, 14, 16),
    )
    straw_strap_uv = uniform_uv(52, 82, 8, 3)
    ankle_wrap_uv = uniform_uv(64, 64, 14, 8)
    # Isolated glowing cyan Ofuda talisman UV: u = 82..90, v = 66..78
    ofuda_uv = box_faces(
        north=(82, 66, 8, 12),
        south=(82, 66, 8, 12),
        east=(82, 66, 8, 12),
        west=(82, 66, 8, 12),
        up=(83, 66, 6, 2),
        down=(83, 76, 6, 2),
    )

    boot_cubes: list[dict[str, Any]] = [
        # 1. Woven Straw Waraji Sandal Sole
        {
            "origin": [bx0, -0.10, -2.58],
            "size": [bw, 0.68, 4.98],
            "uv": waraji_sole_uv,
        },
        # 2. White Tabi Sock Main Foot & Ankle Shaft
        {
            "origin": [r4(bx0 + 0.08), 0.56, -1.84],
            "size": [r4(bw - 0.16), 2.66, 4.10],
            "uv": tabi_uv,
        },
        # 3. 3D Split-Toe Tabi Lobes (inner big-toe + outer four-toe separated by cleft)
        {
            "origin": [r4(inner_toe_x), 0.56, -2.46],
            "size": [r4(inner_toe_w), 1.18, 0.66],
            "uv": uniform_uv(50, 68, 6, 6),
        },
        {
            "origin": [r4(outer_toe_x), 0.56, -2.46],
            "size": [r4(outer_toe_w), 1.18, 0.66],
            "uv": uniform_uv(54, 68, 8, 6),
        },
        # 4. Straw Waraji Hanao Cleft Thong & Foot V-Straps + Heel Loop
        {
            "origin": [r4(cleft_thong_x), 0.56, -2.48],
            "size": [0.28, 1.26, 0.72],
            "uv": straw_strap_uv,
        },
        {
            "origin": [r4(bx0 + 0.02), 1.18, -1.92],
            "size": [r4(bw - 0.04), 0.30, 4.24],
            "uv": straw_strap_uv,
        },
        # 5. Non-Glowing Shaded Turquoise Ankle Cloth Wrap
        {
            "origin": [r4(bx0 + 0.02), 1.92, -2.32],
            "size": [r4(bw - 0.04), 0.98, 4.66],
            "uv": ankle_wrap_uv,
        },
        # 6. Flat Glowing Cyan Ofuda Ankle Talismans (0.18px thin!)
        #    Outer side ankle ofuda
        {
            "origin": [r4(ofuda_side_x), 0.96, -0.52],
            "size": [0.18, 1.70, 0.92],
            "pivot": [r4(ofuda_side_piv_x), 2.62, -0.06],
            "rotation": [0.0, 0.0, ofuda_rz],
            "uv": ofuda_uv,
        },
        #    Front-outer ankle ofuda seal (readable in Frontal & 3/4 views)
        {
            "origin": [r4(ofuda_front_x), 1.05, -2.48],
            "size": [0.84, 1.54, 0.18],
            "pivot": [r4(ofuda_front_x + 0.42), 2.55, -2.34],
            "rotation": [-6.0, 0.0, 0.0],
            "uv": ofuda_uv,
        },
    ]

    return leg_cubes, boot_cubes


def build_wind_ronin_armor_geo() -> dict[str, Any]:
    right_leg_cubes, right_boot_cubes = build_single_leg_and_boot("right")
    left_leg_cubes, left_boot_cubes = build_single_leg_and_boot("left")

    bones: list[dict[str, Any]] = [
        {
            "name": "armorHead",
            "pivot": [0, 24, 0],
            "cubes": build_kasa_and_head_cubes(),
        },
        *build_ribbon_chain("left"),
        *build_ribbon_chain("right"),
        *build_body_and_saya_bones(),
        *build_arm_bones(),
        {
            "name": "armorRightLeg",
            "pivot": [-2, 12, 0],
            "cubes": right_leg_cubes,
        },
        {
            "name": "armorRightBoot",
            "pivot": [-2, 12, 0],
            "cubes": right_boot_cubes,
        },
        {
            "name": "armorLeftLeg",
            "pivot": [2, 12, 0],
            "cubes": left_leg_cubes,
        },
        {
            "name": "armorLeftBoot",
            "pivot": [2, 12, 0],
            "cubes": left_boot_cubes,
        },
    ]

    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.wind_ronin_armor",
                    "texture_width": 128,
                    "texture_height": 128,
                    "visible_bounds_width": 3.5,
                    "visible_bounds_height": 3.8,
                    "visible_bounds_offset": [0, 1.35, 0],
                },
                "bones": bones,
            }
        ],
    }


def main() -> None:
    GEO_PATH.parent.mkdir(parents=True, exist_ok=True)
    geo = build_wind_ronin_armor_geo()
    GEO_PATH.write_text(json.dumps(geo, indent="\t") + "\n", encoding="utf-8")
    print(f"[OK] Wrote {GEO_PATH.relative_to(ROOT)} (bones={len(geo['minecraft:geometry'][0]['bones'])})")


if __name__ == "__main__":
    main()
