#!/usr/bin/env python3
"""
Builds the AAA GeckoLib geometry for Typhoon Whisper:
  src/main/resources/assets/elemental_regalia/geo/item/typhoon_whisper.geo.json

Follows Rule A (Blueprint de Cotas):
  - Total length: 26.00px (y = 0.00 to y = 26.00), root pivot preserved at [0, 3.5, 0].
  - Kashira (beveled golden pommel): y = 0.00..0.84 (0.84px tall, 1.14x1.64px).
  - Tsuka (slim diamond-wrapped handle + fuchi collar): y = 0.82..6.02 (grip 0.94x1.46px).
  - Tsuba (octagonal wind-swirl golden guard): y = 6.00..6.68 (0.68px thick, 3.04px diameter) + seppa.
  - Habaki (golden blade collar): y = 6.68..7.68 (1.00px visible height, 0.68x1.50px).
  - Curved steel blade (sori): 5 C0-continuous segments with 0.30px overlap & progressive X-taper.
  - Kissaki (beveled katana point): angled cutting bevel segments + tapered spine converging to 26.00px apex.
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
    / "item"
    / "typhoon_whisper.geo.json"
)


def r4(x: float) -> float:
    val = round(float(x), 4)
    return 0.0 if abs(val) < 1e-9 else val


def seg_endpoints(
    z_piv: float,
    y_piv: float,
    z_off: float,
    y_bot_rel: float,
    y_top_rel: float,
    depth: float,
    rot_x_deg: float,
) -> dict[str, tuple[float, float]]:
    a = math.radians(-rot_x_deg)
    ca, sa = math.cos(a), math.sin(a)

    def xform(dz: float, dy: float) -> tuple[float, float]:
        y = y_piv + dy * ca - dz * sa
        z = z_piv + dy * sa + dz * ca
        return (z, y)

    return {
        "bot_front": xform(z_off, y_bot_rel),
        "bot_back": xform(z_off + depth, y_bot_rel),
        "top_back": xform(z_off + depth, y_top_rel),
        "top_front": xform(z_off, y_top_rel),
    }


def y_to_blade_v(y: float) -> int:
    # Maps y=26.0 (tip) -> v=14, y=7.4 (base) -> v=58
    t = (26.0 - y) / (26.0 - 7.4)
    return max(14, min(57, int(round(14 + t * 43))))


def blade_uv(y_bot: float, y_top: float, mode: str = "full") -> dict[str, Any]:
    """
    mode:
      - 'full': full 8-texel blade width (cutting edge on -Z, dark spine on +Z)
      - 'bevel_mid': front 5 texels for lower kissaki bevel (glowing -Z edge + silver flat)
      - 'bevel_tip': front 2 texels for upper kissaki needle bevel (glowing -Z edge + silver)
      - 'bevel_inner': non-glowing silver steel filler (u=2..5)
      - 'spine': non-glowing dark blue-steel spine (u=5..8 west, u=16..19 east)
    """
    v0 = y_to_blade_v(y_top)
    v1 = max(v0 + 2, y_to_blade_v(y_bot))
    vh = max(2, min(58 - v0, v1 - v0))

    dark_cap = {"uv": [12, v0], "uv_size": [2, 2]}
    spine_strip = {"uv": [12, v0], "uv_size": [2, vh]}
    edge_strip = {"uv": [8, v0], "uv_size": [2, vh]}

    if mode == "full":
        return {
            "north": edge_strip,
            "south": spine_strip,
            "west": {"uv": [0, v0], "uv_size": [8, vh]},
            "east": {"uv": [16, v0], "uv_size": [8, vh]},
            "up": dark_cap,
            "down": dark_cap,
        }
    if mode == "bevel_mid":
        return {
            "north": edge_strip,
            "south": spine_strip,
            "west": {"uv": [0, v0], "uv_size": [5, vh]},
            "east": {"uv": [19, v0], "uv_size": [5, vh]},
            "up": dark_cap,
            "down": dark_cap,
        }
    if mode == "bevel_tip":
        return {
            "north": edge_strip,
            "south": spine_strip,
            "west": {"uv": [0, v0], "uv_size": [2, vh]},
            "east": {"uv": [22, v0], "uv_size": [2, vh]},
            "up": dark_cap,
            "down": dark_cap,
        }
    if mode == "bevel_inner":
        return {
            "north": spine_strip,
            "south": spine_strip,
            "west": {"uv": [2, v0], "uv_size": [3, vh]},
            "east": {"uv": [19, v0], "uv_size": [3, vh]},
            "up": dark_cap,
            "down": dark_cap,
        }
    # mode == "spine" (smooth silver-to-dark-spine transition so kissaki back blends seamlessly!)
    return {
        "north": spine_strip,
        "south": spine_strip,
        "west": {"uv": [3, v0], "uv_size": [5, vh]},
        "east": {"uv": [16, v0], "uv_size": [5, vh]},
        "up": dark_cap,
        "down": dark_cap,
    }


def gold_fitting_uv(v_base: int = 26, h: int = 4) -> dict[str, Any]:
    return {
        "north": {"uv": [46, v_base], "uv_size": [4, h]},
        "south": {"uv": [46, v_base], "uv_size": [4, h]},
        "east": {"uv": [40, v_base], "uv_size": [6, h]},
        "west": {"uv": [40, v_base], "uv_size": [6, h]},
        "up": {"uv": [41, v_base], "uv_size": [4, 3]},
        "down": {"uv": [41, v_base + max(0, h - 2)], "uv_size": [4, 2]},
    }


def tsuba_plank_uv(with_inlay: bool) -> dict[str, Any]:
    u_face = 40 if with_inlay else 44
    return {
        "north": {"uv": [42, 13], "uv_size": [6, 3]},
        "south": {"uv": [42, 13], "uv_size": [6, 3]},
        "east": {"uv": [40, 13], "uv_size": [12, 3]},
        "west": {"uv": [40, 13], "uv_size": [12, 3]},
        "up": {"uv": [u_face, 0], "uv_size": [4, 12]},
        "down": {"uv": [u_face, 0], "uv_size": [4, 12]},
    }


def build_katana_geo() -> dict[str, Any]:
    # -------------------------------------------------------------------------
    # 1. TSUKA (y = 0.00 .. 6.02)
    # -------------------------------------------------------------------------
    tsuka_cubes = [
        # Kashira bottom bevel finial (y = 0.00 .. 0.16)
        {
            "origin": [-0.46, 0.0, -0.70],
            "size": [0.92, 0.16, 1.40],
            "uv": gold_fitting_uv(30, 3),
        },
        # Kashira main golden pommel cap (y = 0.14 .. 0.84)
        {
            "origin": [-0.57, 0.14, -0.82],
            "size": [1.14, 0.70, 1.64],
            "uv": gold_fitting_uv(26, 5),
        },
        # Tsuka diamond-wrapped navy/sky-blue grip (y = 0.82 .. 5.26)
        {
            "origin": [-0.47, 0.82, -0.73],
            "size": [0.94, 4.44, 1.46],
            "uv": {
                "north": {"uv": [34, 16], "uv_size": [4, 16]},
                "south": {"uv": [34, 16], "uv_size": [4, 16]},
                "east": {"uv": [28, 16], "uv_size": [6, 16]},
                "west": {"uv": [28, 16], "uv_size": [6, 16]},
                "up": {"uv": [28, 32], "uv_size": [4, 4]},
                "down": {"uv": [28, 32], "uv_size": [4, 4]},
            },
        },
        # Fuchi upper golden collar (y = 5.24 .. 6.02)
        {
            "origin": [-0.54, 5.24, -0.80],
            "size": [1.08, 0.78, 1.60],
            "uv": gold_fitting_uv(26, 5),
        },
    ]

    # -------------------------------------------------------------------------
    # 2. TSUBA (Octagonal wind-swirl golden guard, ~0.68px thick, 3.04px diameter)
    # -------------------------------------------------------------------------
    tsuba_cubes = [
        # 0-deg octagonal plank (carries minimal 2px inner cyan wind-inlay on top/bottom)
        {
            "origin": [-0.63, 6.000, -1.52],
            "size": [1.26, 0.680, 3.04],
            "uv": tsuba_plank_uv(with_inlay=True),
        },
        # 90-deg octagonal plank (also carries subtle 2px cardinal wind-inlay so 4 symmetric cardinal accents ring the seppa)
        {
            "origin": [-0.63, 6.003, -1.52],
            "size": [1.26, 0.674, 3.04],
            "pivot": [0, 6.34, 0],
            "rotation": [0, 90, 0],
            "uv": tsuba_plank_uv(with_inlay=True),
        },
        # +45-deg octagonal plank
        {
            "origin": [-0.63, 6.006, -1.52],
            "size": [1.26, 0.668, 3.04],
            "pivot": [0, 6.34, 0],
            "rotation": [0, 45, 0],
            "uv": tsuba_plank_uv(with_inlay=False),
        },
        # -45-deg octagonal plank
        {
            "origin": [-0.63, 6.009, -1.52],
            "size": [1.26, 0.662, 3.04],
            "pivot": [0, 6.34, 0],
            "rotation": [0, -45, 0],
            "uv": tsuba_plank_uv(with_inlay=False),
        },
        # Seppa central golden washer framing the guard (y = 5.96 .. 6.72, leaves v=2 & v=9 groove visible!)
        {
            "origin": [-0.48, 5.96, -0.78],
            "size": [0.96, 0.76, 1.56],
            "uv": gold_fitting_uv(26, 4),
        },
    ]

    # -------------------------------------------------------------------------
    # 3. HABAKI (Clean 1.00px golden blade collar: y = 6.68 .. 7.68)
    # -------------------------------------------------------------------------
    habaki_cubes = [
        {
            "origin": [-0.34, 6.64, -0.78],
            "size": [0.68, 1.04, 1.50],
            "uv": {
                "north": {"uv": [46, 18], "uv_size": [4, 5]},
                "south": {"uv": [46, 18], "uv_size": [4, 5]},
                "east": {"uv": [40, 18], "uv_size": [6, 5]},
                "west": {"uv": [40, 18], "uv_size": [6, 5]},
                "up": {"uv": [41, 18], "uv_size": [4, 3]},
                "down": {"uv": [41, 21], "uv_size": [4, 2]},
            },
        }
    ]

    # -------------------------------------------------------------------------
    # 4. CURVED BLADE (5 overlapping segments, 0.30px overlap) + BEVELED KISSAKI
    # -------------------------------------------------------------------------
    blade_cubes: list[dict[str, Any]] = []

    main_specs = [
        # (length_above_hinge, depth_z, rot_x, width_x, overlap_below)
        (3.32, 1.38, -0.5, 0.46, 0.30),
        (3.35, 1.35, -1.6, 0.44, 0.30),
        (3.30, 1.31, -2.8, 0.42, 0.30),
        (3.15, 1.27, -4.1, 0.40, 0.30),
        (2.88, 1.22, -5.5, 0.38, 0.30),
    ]

    zp, yp = -0.74, 7.68
    zb_last, yb_last = 0.0, 0.0

    for L, depth, rx, wx, ov in main_specs:
        pts = seg_endpoints(zp, yp, 0.0, -ov, L, depth, rx)
        blade_cubes.append({
            "origin": [r4(-wx * 0.5), r4(yp - ov), r4(zp)],
            "size": [r4(wx), r4(L + ov), r4(depth)],
            "pivot": [0.0, r4(yp), r4(zp)],
            "rotation": [rx, 0.0, 0.0],
            "uv": blade_uv(pts["bot_front"][1], pts["top_front"][1], mode="full"),
        })
        zp, yp = pts["top_front"]
        zb_last, yb_last = pts["top_back"]

    # Kissaki (y = 23.67 .. 26.00):
    # Spine apex target at y = 26.00 along natural -6.2 deg spine curve
    sp_top_pts = seg_endpoints(zb_last, yb_last, -0.12, -0.30, 2.48, 0.12, -6.2)
    apex_z, apex_y = sp_top_pts["top_back"]

    # Kissaki Bevel Segment 1 (fukura lower bevel, rx = -19.5 deg, outermost X-layer of kissaki: wx=0.36)
    k1_rx = -19.5
    k1_L = 1.38
    k1_d = 0.88
    k1_wx = 0.36
    k1_pts = seg_endpoints(zp, yp, 0.0, 0.0, k1_L, k1_d, k1_rx)
    blade_cubes.append({
        "origin": [r4(-k1_wx * 0.5), r4(yp), r4(zp)],
        "size": [r4(k1_wx), r4(k1_L), r4(k1_d)],
        "pivot": [0.0, r4(yp), r4(zp)],
        "rotation": [k1_rx, 0.0, 0.0],
        "uv": blade_uv(yp, k1_pts["top_front"][1], mode="bevel_mid"),
    })
    kf_mid, yf_mid = k1_pts["top_front"]

    # Kissaki Bevel Segment 2 (upper razor bevel converging directly into the 26.00px apex, wx=0.34 > inner/spine!)
    dz_k2 = (apex_z - 0.10) - kf_mid
    dy_k2 = apex_y - yf_mid
    k2_rx = round(-math.degrees(math.atan2(dz_k2, dy_k2)), 2)
    k2_L = round(math.hypot(dz_k2, dy_k2), 4)
    k2_wx = 0.34
    blade_cubes.append({
        "origin": [r4(-k2_wx * 0.5), r4(yf_mid), r4(kf_mid)],
        "size": [r4(k2_wx), r4(k2_L), 0.14],
        "pivot": [0.0, r4(yf_mid), r4(kf_mid)],
        "rotation": [k2_rx, 0.0, 0.0],
        "uv": blade_uv(yf_mid, apex_y, mode="bevel_tip"),
    })

    # Inner bevel core (set back +0.08 in Z from cutting edge & narrower wx=0.30 so it NEVER occludes front bevel!)
    blade_cubes.append({
        "origin": [-0.15, r4(yf_mid), r4(kf_mid + 0.08)],
        "size": [0.30, r4(k2_L * 0.68), 0.30],
        "pivot": [0.0, r4(yf_mid), r4(kf_mid)],
        "rotation": [k2_rx, 0.0, 0.0],
        "uv": blade_uv(yf_mid, yf_mid + 0.85, mode="bevel_inner"),
    })
    for sp_d, sp_L, sp_wx in [
        (0.62, 1.66, 0.32),
        (0.26, 2.22, 0.28),
        (0.12, 2.48, 0.24),
    ]:
        blade_cubes.append({
            "origin": [r4(-sp_wx * 0.5), r4(yb_last - 0.30), r4(zb_last - sp_d)],
            "size": [r4(sp_wx), r4(sp_L + 0.30), r4(sp_d)],
            "pivot": [0.0, r4(yb_last), r4(zb_last)],
            "rotation": [-6.2, 0.0, 0.0],
            "uv": blade_uv(yb_last, yb_last + sp_L, mode="spine"),
        })

    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.typhoon_whisper",
                    "texture_width": 64,
                    "texture_height": 64,
                    "visible_bounds_width": 2,
                    "visible_bounds_height": 3.5,
                    "visible_bounds_offset": [0, 1.25, 0],
                },
                "bones": [
                    {
                        "name": "katana_root",
                        "pivot": [0, 3.5, 0],
                    },
                    {
                        "name": "tsuka",
                        "parent": "katana_root",
                        "pivot": [0, 3.0, 0],
                        "cubes": tsuka_cubes,
                    },
                    {
                        "name": "tsuba",
                        "parent": "katana_root",
                        "pivot": [0, 6.34, 0],
                        "cubes": tsuba_cubes,
                    },
                    {
                        "name": "habaki",
                        "parent": "katana_root",
                        "pivot": [0, 7.16, 0],
                        "cubes": habaki_cubes,
                    },
                    {
                        "name": "blade",
                        "parent": "katana_root",
                        "pivot": [0, 7.68, 0],
                        "cubes": blade_cubes,
                    },
                ],
            }
        ],
    }


def main() -> None:
    GEO_PATH.parent.mkdir(parents=True, exist_ok=True)
    geo = build_katana_geo()
    GEO_PATH.write_text(json.dumps(geo, indent="\t") + "\n", encoding="utf-8")
    print(f"[OK] Wrote {GEO_PATH.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
