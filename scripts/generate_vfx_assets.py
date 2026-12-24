#!/usr/bin/env python3
"""
generate_vfx_assets.py - Reproducibly generates Milestone 4B 3D GeckoLib VFX assets:
  1. wind_slash_arc:
     - assets/elemental_regalia/geo/entity/wind_slash_arc.geo.json
     - assets/elemental_regalia/textures/entity/wind_slash_arc.png (64x64 RGBA)
     - assets/elemental_regalia/animations/wind_slash_arc.animation.json (0.40s 'slash')
  2. cyclone_vortex:
     - assets/elemental_regalia/geo/entity/cyclone_vortex.geo.json
     - assets/elemental_regalia/textures/entity/cyclone_vortex.png (64x64 RGBA)
     - assets/elemental_regalia/animations/cyclone_vortex.animation.json (0.90s 'vortex')
"""

from __future__ import annotations

import json
import math
from pathlib import Path
from typing import Any

from PIL import Image, ImageFilter

MOD_ID = "elemental_regalia"
ROOT = Path(__file__).resolve().parent.parent
ASSETS_DIR = ROOT / "src" / "main" / "resources" / "assets" / MOD_ID
GEO_ENTITY_DIR = ASSETS_DIR / "geo" / "entity"
TEX_ENTITY_DIR = ASSETS_DIR / "textures" / "entity"
ANIM_DIR = ASSETS_DIR / "animations"


def r4(value: float) -> float:
    rounded = round(float(value), 4)
    return 0.0 if abs(rounded) < 1e-9 else rounded


def clamp_byte(value: float) -> int:
    return max(0, min(255, int(round(value))))


def lerp(a: float, b: float, t: float) -> float:
    return a + (b - a) * t


def smoothstep(edge0: float, edge1: float, x: float) -> float:
    if abs(edge1 - edge0) < 1e-9:
        return 0.0
    t = max(0.0, min(1.0, (x - edge0) / (edge1 - edge0)))
    return t * t * (3.0 - 2.0 * t)


# =============================================================================
# 1. WIND SLASH ARC (64x64 RGBA texture + 135-deg R=2.2-block crescent + 0.40s anim)
# =============================================================================

def generate_wind_slash_arc_texture() -> Path:
    """
    Generates a 64x64 RGBA emissive slash gradient:
      - u in [4..60]: angular span across the 135-degree crescent (transparent fade at tips u<=4, u>=60).
      - v in [6..56]: radial depth from bright incandescent white leading edge (v=6..9)
        -> luminous cyan #5EF2FF (v=10..22) -> translucent azure wake (v=23..56, alpha->0).
      - [0..3, 0..3] kept strictly RGBA(0,0,0,0) for invisible internal segment end-caps.
      - [4..60, 1..3] bright white-cyan strip for the outer cutting rim ('north' face).
    """
    w, h = 64, 64
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = img.load()

    # Outer cutting-edge rim strip (v = 1..3, u = 5..58)
    for u in range(5, 59):
        u_norm = (u - 31.5) / 27.0  # -1..+1
        tip_fade = math.pow(max(0.0, 1.0 - u_norm * u_norm), 0.75)
        alpha = clamp_byte(245.0 * tip_fade)
        if alpha > 0:
            for v in range(1, 4):
                px[u, v] = (242, 254, 255, alpha)

    # Main crescent surface gradient (u = 4..59, v = 6..57)
    for v in range(6, 58):
        # radial_t: 0.0 at front cutting edge (v=6), 1.0 at trailing wake (v=57)
        radial_t = (v - 6.0) / 51.0

        for u in range(4, 60):
            u_norm = (u - 31.5) / 28.0  # -1..+1 across crescent horns
            if abs(u_norm) >= 1.0:
                continue

            # Crescent silhouette taper: wake fades faster near the sharp tips
            horn_envelope = math.pow(max(0.0, 1.0 - u_norm * u_norm), 0.62)
            effective_t = radial_t / max(0.18, horn_envelope)
            if effective_t >= 1.0:
                continue

            # Subtle wind-filament streaks flowing along the arc
            streak_wave = 0.5 + 0.5 * math.sin(u * 0.52 + radial_t * 11.0)
            streak_fine = 0.5 + 0.5 * math.cos(u * 0.95 - radial_t * 16.5)
            filament = 0.84 + 0.16 * (0.6 * streak_wave + 0.4 * streak_fine)

            # Color stops:
            # 0.00..0.14: Incandescent White (#FFFFFF) -> Ice Cyan (#C8FCFF)
            # 0.14..0.42: Ice Cyan -> Luminous Cyan (#5EF2FF = 94, 242, 255)
            # 0.42..0.78: Luminous Cyan -> Translucent Sky/Cerulean (#24A8E8)
            # 0.78..1.00: Cerulean -> Deep Wind Blue (#0E63B8) fading to transparent
            if effective_t < 0.14:
                k = effective_t / 0.14
                r = lerp(255.0, 210.0, k)
                g = lerp(255.0, 252.0, k)
                b = 255.0
                base_alpha = lerp(252.0, 240.0, k)
            elif effective_t < 0.42:
                k = (effective_t - 0.14) / 0.28
                r = lerp(210.0, 94.0, k)
                g = lerp(252.0, 242.0, k)
                b = 255.0
                base_alpha = lerp(240.0, 198.0, k)
            elif effective_t < 0.78:
                k = (effective_t - 0.42) / 0.36
                r = lerp(94.0, 36.0, k)
                g = lerp(242.0, 168.0, k)
                b = lerp(255.0, 232.0, k)
                base_alpha = lerp(198.0, 88.0, k)
            else:
                k = (effective_t - 0.78) / 0.22
                r = lerp(36.0, 16.0, k)
                g = lerp(168.0, 108.0, k)
                b = lerp(232.0, 196.0, k)
                base_alpha = lerp(88.0, 0.0, smoothstep(0.0, 1.0, k))

            # Extra highlight filament near the mid-wake
            if 0.24 < effective_t < 0.34 and streak_wave > 0.72:
                boost = (streak_wave - 0.72) / 0.28 * 0.35
                r = lerp(r, 235.0, boost)
                g = lerp(g, 253.0, boost)
                b = 255.0

            # Soft outer border feathering so edges are 100% transparent
            edge_feather = smoothstep(0.0, 0.06, 1.0 - abs(u_norm)) * smoothstep(0.0, 0.04, effective_t + 0.04)
            alpha = clamp_byte(base_alpha * filament * edge_feather * math.pow(horn_envelope, 0.35))
            if alpha > 0:
                px[u, v] = (clamp_byte(r), clamp_byte(g), clamp_byte(b), alpha)

    # Very light Gaussian polish on alpha/RGB while preserving crisp leading edge & transparent 1px border
    blurred = img.filter(ImageFilter.GaussianBlur(radius=0.55))
    bpx = blurred.load()
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    opx = out.load()
    for y in range(1, h - 1):
        for x in range(4, w - 1):
            r0, g0, b0, a0 = px[x, y]
            r1, g1, b1, a1 = bpx[x, y]
            if y <= 10:
                opx[x, y] = (max(r0, r1), max(g0, g1), max(b0, b1), max(a0, a1))
            else:
                opx[x, y] = (r1, g1, b1, a1)

    # Guarantee [0..3, 0..3] stays completely transparent for hidden seam faces
    for y in range(4):
        for x in range(4):
            opx[x, y] = (0, 0, 0, 0)

    out_path = TEX_ENTITY_DIR / "wind_slash_arc.png"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out.save(out_path, format="PNG")
    return out_path


def build_wind_slash_arc_geo() -> Path:
    """
    Builds a curved, razor-sharp 135-degree crescent blade (~0.25px thickness, radius ~2.2 blocks = 35.2px).
    Center of curvature is placed at [0, 0, 18.4] (1.15 blocks behind the entity, matching player's pivot
    when the entity spawns ~1.1 blocks ahead of the player's eyes).
    """
    center_z = 18.4
    base_radius = 35.2  # 2.20 blocks (35.2 Blockbench pixels)
    total_span_deg = 135.0
    num_segments = 11
    half_span = total_span_deg * 0.5
    d_theta = total_span_deg / num_segments

    transparent_uv = {"uv": [0, 0], "uv_size": [2, 2]}
    arc_cubes: list[dict[str, Any]] = []

    for i in range(num_segments):
        theta0 = -half_span + i * d_theta
        theta1 = theta0 + d_theta
        theta_mid = 0.5 * (theta0 + theta1)
        norm_pos = abs(theta_mid) / half_span  # 0 at apex, 1 at tips

        # Slight organic sweep: 35.2px radius at center, 33.6px at tips
        r_outer = base_radius - 1.6 * (norm_pos * norm_pos)

        # Crescent chord thickness (radial blade depth): 11.6px at center -> 2.4px razor tips
        radial_depth = 2.4 + 9.2 * math.pow(math.cos(norm_pos * math.pi * 0.5), 0.85)

        # Segment arc chord width with tiny overlap so joints never gap
        half_rad = math.radians(d_theta * 0.5)
        seg_width = 2.0 * r_outer * math.sin(half_rad) + 0.42

        # ~0.25px thickness, micro-staggered by 0.008px between odd/even segments to eliminate Z-fighting
        thickness = 0.254 if (i % 2 == 0) else 0.244

        rad_mid = math.radians(theta_mid)
        # Position of outer cutting edge midpoint on circle around (0, 0, center_z)
        # Note: in .geo.json, -Z is forward; Ry(+theta_mid) rotates (0, 0, -R) to (-R*sin(theta), 0, -R*cos(theta))
        piv_x = -r_outer * math.sin(rad_mid)
        piv_z = center_z - r_outer * math.cos(rad_mid)

        # Map segment cleanly across u in [5..58]
        u0 = round(5.0 + (i / num_segments) * 53.0, 2)
        du = round(53.0 / num_segments, 2)

        arc_cubes.append({
            "origin": [r4(piv_x - seg_width * 0.5), r4(-thickness * 0.5), r4(piv_z)],
            "size": [r4(seg_width), r4(thickness), r4(radial_depth)],
            "pivot": [r4(piv_x), 0.0, r4(piv_z)],
            "rotation": [0.0, r4(theta_mid), 0.0],
            "uv": {
                "north": {"uv": [u0, 1], "uv_size": [du, 2]},
                "south": transparent_uv,
                "east": transparent_uv,
                "west": transparent_uv,
                "up": {"uv": [u0, 57], "uv_size": [du, -51]},
                "down": {"uv": [u0, 6], "uv_size": [du, 51]},
            },
        })

    # Secondary outer wind-wisp streak segments (ultra-thin 0.14px, slightly wider radius for layered depth)
    streak_cubes: list[dict[str, Any]] = []
    streak_angles = [-44.0, -22.0, 0.0, 22.0, 44.0]
    for idx, ang in enumerate(streak_angles):
        rad = math.radians(ang)
        r_streak = base_radius + 1.15
        piv_x = -r_streak * math.sin(rad)
        piv_z = center_z - r_streak * math.cos(rad)
        w_seg = 7.4 if idx != 2 else 8.6
        d_seg = 3.0 if idx != 2 else 3.8
        y_off = 0.20 if (idx % 2 == 0) else -0.34
        u0 = round(12.0 + idx * 8.0, 2)
        streak_cubes.append({
            "origin": [r4(piv_x - w_seg * 0.5), r4(y_off), r4(piv_z)],
            "size": [r4(w_seg), 0.14, r4(d_seg)],
            "pivot": [r4(piv_x), 0.0, r4(piv_z)],
            "rotation": [0.0, r4(ang), 0.0],
            "uv": {
                "north": {"uv": [u0, 1], "uv_size": [8, 2]},
                "south": transparent_uv,
                "east": transparent_uv,
                "west": transparent_uv,
                "up": {"uv": [u0, 28], "uv_size": [8, -22]},
                "down": {"uv": [u0, 6], "uv_size": [8, 22]},
            },
        })

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.wind_slash_arc",
                    "texture_width": 64,
                    "texture_height": 64,
                    "visible_bounds_width": 6.0,
                    "visible_bounds_height": 3.0,
                    "visible_bounds_offset": [0, 0.25, 0],
                },
                "bones": [
                    {
                        "name": "arc_root",
                        "pivot": [0.0, 0.0, center_z],
                        "cubes": arc_cubes,
                    },
                    {
                        "name": "arc_streak",
                        "parent": "arc_root",
                        "pivot": [0.0, 0.0, center_z],
                        "cubes": streak_cubes,
                    },
                ],
            }
        ],
    }

    out_path = GEO_ENTITY_DIR / "wind_slash_arc.geo.json"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")
    return out_path


def build_wind_slash_arc_animation() -> Path:
    """
    0.40s 'slash' animation:
    Rapid outward expansion + rotational sweep + smooth final thinning/shrink
    using easeOutCubic and easeInOutSine (no linear keyframes).
    """
    anim = {
        "format_version": "1.8.0",
        "animations": {
            "slash": {
                "loop": "hold_on_last_frame",
                "animation_length": 0.40,
                "bones": {
                    "arc_root": {
                        "rotation": {
                            "0.0": {
                                "vector": [0.0, -34.0, 0.0],
                                "easing": "easeOutCubic",
                            },
                            "0.14": {
                                "vector": [0.0, 6.0, 0.0],
                                "easing": "easeOutCubic",
                            },
                            "0.28": {
                                "vector": [0.0, 24.0, 0.0],
                                "easing": "easeInOutSine",
                            },
                            "0.40": {
                                "vector": [0.0, 36.0, 0.0],
                                "easing": "easeInOutSine",
                            },
                        },
                        "scale": {
                            "0.0": {
                                "vector": [0.54, 1.0, 0.54],
                                "easing": "easeOutCubic",
                            },
                            "0.14": {
                                "vector": [1.06, 1.0, 1.06],
                                "easing": "easeOutCubic",
                            },
                            "0.28": {
                                "vector": [1.12, 0.80, 1.12],
                                "easing": "easeInOutSine",
                            },
                            "0.40": {
                                "vector": [0.90, 0.12, 0.96],
                                "easing": "easeInOutSine",
                            },
                        },
                    },
                    "arc_streak": {
                        "rotation": {
                            "0.0": {
                                "vector": [0.0, -14.0, 0.0],
                                "easing": "easeOutCubic",
                            },
                            "0.18": {
                                "vector": [0.0, 10.0, 0.0],
                                "easing": "easeInOutSine",
                            },
                            "0.40": {
                                "vector": [0.0, 22.0, 0.0],
                                "easing": "easeInOutSine",
                            },
                        },
                        "scale": {
                            "0.0": {
                                "vector": [0.75, 1.0, 0.75],
                                "easing": "easeOutCubic",
                            },
                            "0.16": {
                                "vector": [1.05, 1.0, 1.05],
                                "easing": "easeOutCubic",
                            },
                            "0.40": {
                                "vector": [0.85, 0.10, 0.92],
                                "easing": "easeInOutSine",
                            },
                        },
                    },
                },
            }
        },
        "geckolib_format_version": 2,
    }

    out_path = ANIM_DIR / "wind_slash_arc.animation.json"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(anim, indent=2) + "\n", encoding="utf-8")
    return out_path


# =============================================================================
# 2. CYCLONE VORTEX (64x64 RGBA texture + 3 spiral rings + 2 outer gust blades + 0.90s anim)
# =============================================================================

def generate_cyclone_vortex_texture() -> Path:
    """
    Generates a 64x64 RGBA texture with luminous white-cyan translucent wind streaks:
      - Band 1 (v = 6..21): Lower/Mid high-energy spiral ribbon streaks (horizontal tile u = 4..60).
      - Band 2 (v = 24..39): Upper wide wind-ribbon streaks (horizontal tile u = 4..60).
      - Band 3 (v = 42..59): Sweeping exterior gust-blade tapered slashes (u = 4..60).
      - [0..3, 0..3] kept strictly RGBA(0,0,0,0) for transparent end-caps/rims.
    """
    w, h = 64, 64
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = img.load()

    def paint_ribbon_band(v_start: int, v_end: int, phase: float, freq: float, peak_alpha: float) -> None:
        span_v = float(v_end - v_start)
        for v in range(v_start, v_end + 1):
            vt = (v - v_start) / span_v  # 0..1 top to bottom of ribbon
            # Soft vertical bell profile so top & bottom edges of every ring fade cleanly to 0
            vert_env = math.sin(vt * math.pi)
            vert_env = math.pow(max(0.0, vert_env), 0.78)

            for u in range(4, 60):
                ut = (u - 4.0) / 56.0  # 0..1 periodic across 8 ring segments
                ang = ut * math.pi * 2.0

                # Flowing diagonal wind currents along the spiral ribbon
                wave1 = 0.5 + 0.5 * math.sin(ang * freq + vt * 5.2 + phase)
                wave2 = 0.5 + 0.5 * math.cos(ang * (freq + 1.0) - vt * 4.0 + phase * 1.7)
                streak = 0.55 * wave1 + 0.45 * wave2

                # Sharp bright white-cyan core filaments riding the ribbon center
                core_line = math.exp(-math.pow((vt - (0.48 + 0.14 * math.sin(ang * 2.0 + phase))) / 0.18, 2.0))
                whiteness = max(0.0, min(1.0, 0.55 * core_line + 0.45 * math.pow(streak, 2.2)))

                r = lerp(52.0, 252.0, whiteness)
                g = lerp(224.0, 255.0, whiteness)
                b = 255.0

                alpha_factor = vert_env * (0.38 + 0.62 * streak) * (0.65 + 0.35 * core_line)
                alpha = clamp_byte(peak_alpha * alpha_factor)
                if alpha > 0:
                    px[u, v] = (clamp_byte(r), clamp_byte(g), clamp_byte(b), alpha)

    paint_ribbon_band(6, 21, phase=0.0, freq=2.0, peak_alpha=235.0)
    paint_ribbon_band(24, 39, phase=1.35, freq=3.0, peak_alpha=215.0)

    # Band 3 (v = 42..59): Exterior gust blades (tapered at both ends u=4 and u=59!)
    for v in range(42, 60):
        vt = (v - 42.0) / 17.0
        vert_env = math.pow(max(0.0, math.sin(vt * math.pi)), 0.65)
        for u in range(5, 59):
            ut = (u - 5.0) / 53.0
            horiz_taper = math.pow(max(0.0, math.sin(ut * math.pi)), 0.60)
            crest = math.exp(-math.pow((vt - 0.35) / 0.22, 2.0))
            swirl = 0.5 + 0.5 * math.sin(ut * math.pi * 3.0 + vt * 3.5)

            whiteness = max(0.0, min(1.0, 0.65 * crest + 0.35 * swirl))
            r = lerp(84.0, 255.0, whiteness)
            g = lerp(238.0, 255.0, whiteness)
            b = 255.0
            alpha = clamp_byte(242.0 * vert_env * horiz_taper * (0.52 + 0.48 * crest))
            if alpha > 0:
                px[u, v] = (clamp_byte(r), clamp_byte(g), clamp_byte(b), alpha)

    blurred = img.filter(ImageFilter.GaussianBlur(radius=0.5))
    bpx = blurred.load()
    for x in range(4):
        for y in range(4):
            bpx[x, y] = (0, 0, 0, 0)

    out_path = TEX_ENTITY_DIR / "cyclone_vortex.png"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    blurred.save(out_path, format="PNG")
    return out_path


def build_spiral_ring_cubes(
    radius: float,
    y_base: float,
    ribbon_height: float,
    spiral_rise: float,
    flare_deg: float,
    helix_tilt_deg: float,
    v_uv: int,
    vh_uv: int,
    num_sides: int = 8,
) -> list[dict[str, Any]]:
    """
    Constructs an 8-segment ascending spiral funnel ribbon around Y-axis.
    Each plate is ~0.32px thick, flared outward to form a stylized funnel cone,
    and tilted tangentially so the 8 plates climb in a helical wind spiral.
    """
    transparent_uv = {"uv": [0, 0], "uv_size": [2, 2]}
    cubes: list[dict[str, Any]] = []
    step_deg = 360.0 / num_sides
    half_rad = math.radians(step_deg * 0.5)
    chord_width = 2.0 * radius * math.sin(half_rad) + 0.55

    for i in range(num_sides):
        ang_deg = i * step_deg
        ang_rad = math.radians(ang_deg)
        frac = i / num_sides

        # Helical climb along the spiral turn
        y_center = y_base + spiral_rise * frac
        r_seg = radius + 0.65 * frac

        piv_x = -r_seg * math.sin(ang_rad)
        piv_z = -r_seg * math.cos(ang_rad)
        thickness = 0.32 if (i % 2 == 0) else 0.30

        u0 = round(4.0 + frac * 56.0, 2)
        du = round(56.0 / num_sides, 2)
        face_uv = {"uv": [u0, v_uv], "uv_size": [du, vh_uv]}

        cubes.append({
            "origin": [
                r4(piv_x - chord_width * 0.5),
                r4(y_center - ribbon_height * 0.5),
                r4(piv_z - thickness * 0.5),
            ],
            "size": [r4(chord_width), r4(ribbon_height), r4(thickness)],
            "pivot": [r4(piv_x), r4(y_center), r4(piv_z)],
            "rotation": [r4(-flare_deg), r4(ang_deg), r4(helix_tilt_deg)],
            "uv": {
                "north": face_uv,
                "south": face_uv,
                "east": transparent_uv,
                "west": transparent_uv,
                "up": transparent_uv,
                "down": transparent_uv,
            },
        })

    return cubes


def build_outer_gust_blade_cubes(start_angle_deg: float) -> list[dict[str, Any]]:
    """
    Builds one exterior sweeping wind-gust blade (4 connected helical segments)
    spiraling outside the 3 funnel rings from y=3.5 up to y=24.5.
    """
    transparent_uv = {"uv": [0, 0], "uv_size": [2, 2]}
    specs = [
        # (angle_offset, radius, y_center, width, height, flare_x, tilt_z, u0, du)
        (0.0, 10.2, 5.2, 8.2, 3.6, 18.0, 28.0, 5.0, 13.0),
        (38.0, 13.4, 10.4, 9.6, 4.2, 20.0, 26.0, 18.0, 14.0),
        (78.0, 16.8, 16.2, 10.8, 4.5, 22.0, 24.0, 32.0, 14.0),
        (118.0, 19.8, 22.0, 10.2, 3.8, 24.0, 21.0, 46.0, 12.0),
    ]
    cubes: list[dict[str, Any]] = []
    for idx, (d_ang, rad, yc, w, h, fx, tz, u0, du) in enumerate(specs):
        ang_deg = start_angle_deg + d_ang
        ang_rad = math.radians(ang_deg)
        piv_x = -rad * math.sin(ang_rad)
        piv_z = -rad * math.cos(ang_rad)
        thick = 0.28 if (idx % 2 == 0) else 0.26
        face_uv = {"uv": [u0, 42], "uv_size": [du, 17]}

        cubes.append({
            "origin": [r4(piv_x - w * 0.5), r4(yc - h * 0.5), r4(piv_z - thick * 0.5)],
            "size": [r4(w), r4(h), r4(thick)],
            "pivot": [r4(piv_x), r4(yc), r4(piv_z)],
            "rotation": [r4(-fx), r4(ang_deg), r4(tz)],
            "uv": {
                "north": face_uv,
                "south": face_uv,
                "east": transparent_uv,
                "west": transparent_uv,
                "up": transparent_uv,
                "down": transparent_uv,
            },
        })
    return cubes


def build_cyclone_vortex_geo() -> Path:
    """
    3 ascending spiral wind-funnel rings + 2 exterior sweeping wind-gust blades
    with base root pivot strictly at [0, 0, 0].
    """
    ring_lower_cubes = build_spiral_ring_cubes(
        radius=7.4,
        y_base=3.2,
        ribbon_height=4.4,
        spiral_rise=2.2,
        flare_deg=14.0,
        helix_tilt_deg=9.0,
        v_uv=6,
        vh_uv=15,
    )
    ring_mid_cubes = build_spiral_ring_cubes(
        radius=12.4,
        y_base=11.0,
        ribbon_height=5.4,
        spiral_rise=2.8,
        flare_deg=18.0,
        helix_tilt_deg=10.5,
        v_uv=6,
        vh_uv=15,
    )
    ring_upper_cubes = build_spiral_ring_cubes(
        radius=17.4,
        y_base=19.8,
        ribbon_height=6.2,
        spiral_rise=3.2,
        flare_deg=22.0,
        helix_tilt_deg=12.0,
        v_uv=24,
        vh_uv=15,
    )

    gust_blade_1_cubes = build_outer_gust_blade_cubes(start_angle_deg=15.0)
    gust_blade_2_cubes = build_outer_gust_blade_cubes(start_angle_deg=195.0)

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.cyclone_vortex",
                    "texture_width": 64,
                    "texture_height": 64,
                    "visible_bounds_width": 4.5,
                    "visible_bounds_height": 3.5,
                    "visible_bounds_offset": [0, 1.25, 0],
                },
                "bones": [
                    {
                        "name": "vortex_root",
                        "pivot": [0.0, 0.0, 0.0],
                    },
                    {
                        "name": "ring_lower",
                        "parent": "vortex_root",
                        "pivot": [0.0, 4.0, 0.0],
                        "cubes": ring_lower_cubes,
                    },
                    {
                        "name": "ring_mid",
                        "parent": "vortex_root",
                        "pivot": [0.0, 12.2, 0.0],
                        "cubes": ring_mid_cubes,
                    },
                    {
                        "name": "ring_upper",
                        "parent": "vortex_root",
                        "pivot": [0.0, 21.2, 0.0],
                        "cubes": ring_upper_cubes,
                    },
                    {
                        "name": "gust_blade_1",
                        "parent": "vortex_root",
                        "pivot": [0.0, 0.0, 0.0],
                        "cubes": gust_blade_1_cubes,
                    },
                    {
                        "name": "gust_blade_2",
                        "parent": "vortex_root",
                        "pivot": [0.0, 0.0, 0.0],
                        "cubes": gust_blade_2_cubes,
                    },
                ],
            }
        ],
    }

    out_path = GEO_ENTITY_DIR / "cyclone_vortex.geo.json"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")
    return out_path


def build_cyclone_vortex_animation() -> Path:
    """
    0.90s 'vortex' animation:
    High-speed Y rotation across all 3 funnel rings and 2 outer gust blades,
    radial expansion, and smooth vertical rise until dissipating at 0.90s (easeInOutSine).
    """
    anim = {
        "format_version": "1.8.0",
        "animations": {
            "vortex": {
                "loop": "hold_on_last_frame",
                "animation_length": 0.90,
                "bones": {
                    "vortex_root": {
                        "position": {
                            "0.0": {
                                "vector": [0.0, 0.0, 0.0],
                                "easing": "easeInOutSine",
                            },
                            "0.45": {
                                "vector": [0.0, 3.2, 0.0],
                                "easing": "easeInOutSine",
                            },
                            "0.90": {
                                "vector": [0.0, 7.5, 0.0],
                                "easing": "easeInOutSine",
                            },
                        },
                        "scale": {
                            "0.0": {
                                "vector": [0.38, 0.45, 0.38],
                                "easing": "easeOutCubic",
                            },
                            "0.22": {
                                "vector": [1.02, 1.04, 1.02],
                                "easing": "easeOutCubic",
                            },
                            "0.62": {
                                "vector": [1.26, 1.18, 1.26],
                                "easing": "easeInOutSine",
                            },
                            "0.90": {
                                "vector": [1.48, 0.08, 1.48],
                                "easing": "easeInOutSine",
                            },
                        },
                    },
                    "ring_lower": {
                        "rotation": {
                            "0.0": {
                                "vector": [0.0, 0.0, 0.0],
                                "easing": "easeInOutSine",
                            },
                            "0.90": {
                                "vector": [0.0, 540.0, 0.0],
                                "easing": "easeInOutSine",
                            },
                        }
                    },
                    "ring_mid": {
                        "rotation": {
                            "0.0": {
                                "vector": [0.0, 0.0, 0.0],
                                "easing": "easeInOutSine",
                            },
                            "0.90": {
                                "vector": [0.0, 450.0, 0.0],
                                "easing": "easeInOutSine",
                            },
                        }
                    },
                    "ring_upper": {
                        "rotation": {
                            "0.0": {
                                "vector": [0.0, 0.0, 0.0],
                                "easing": "easeInOutSine",
                            },
                            "0.90": {
                                "vector": [0.0, 360.0, 0.0],
                                "easing": "easeInOutSine",
                            },
                        }
                    },
                    "gust_blade_1": {
                        "rotation": {
                            "0.0": {
                                "vector": [0.0, 0.0, 0.0],
                                "easing": "easeInOutSine",
                            },
                            "0.90": {
                                "vector": [0.0, 620.0, 0.0],
                                "easing": "easeInOutSine",
                            },
                        },
                        "scale": {
                            "0.0": {
                                "vector": [0.65, 0.70, 0.65],
                                "easing": "easeOutCubic",
                            },
                            "0.25": {
                                "vector": [1.06, 1.05, 1.06],
                                "easing": "easeInOutSine",
                            },
                            "0.90": {
                                "vector": [1.28, 0.20, 1.28],
                                "easing": "easeInOutSine",
                            },
                        },
                    },
                    "gust_blade_2": {
                        "rotation": {
                            "0.0": {
                                "vector": [0.0, 0.0, 0.0],
                                "easing": "easeInOutSine",
                            },
                            "0.90": {
                                "vector": [0.0, 620.0, 0.0],
                                "easing": "easeInOutSine",
                            },
                        },
                        "scale": {
                            "0.0": {
                                "vector": [0.65, 0.70, 0.65],
                                "easing": "easeOutCubic",
                            },
                            "0.25": {
                                "vector": [1.06, 1.05, 1.06],
                                "easing": "easeInOutSine",
                            },
                            "0.90": {
                                "vector": [1.28, 0.20, 1.28],
                                "easing": "easeInOutSine",
                            },
                        },
                    },
                },
            }
        },
        "geckolib_format_version": 2,
    }

    out_path = ANIM_DIR / "cyclone_vortex.animation.json"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(anim, indent=2) + "\n", encoding="utf-8")
    return out_path


def main() -> None:
    written = [
        generate_wind_slash_arc_texture(),
        build_wind_slash_arc_geo(),
        build_wind_slash_arc_animation(),
        generate_cyclone_vortex_texture(),
        build_cyclone_vortex_geo(),
        build_cyclone_vortex_animation(),
    ]
    for path in written:
        print(f"[OK] Generated {path.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
