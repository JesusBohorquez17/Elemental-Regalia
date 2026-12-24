#!/usr/bin/env python3
"""
preview_geo.py - Textured 4-view software Z-buffer renderer for GeckoLib / Bedrock
.geo.json models with box-UV, per-face UV, bone/cube rotations, and _glowmask.png
emissive verification.

Usage:
    python scripts/preview_geo.py <model.geo.json> [texture.png] [glowmask.png] [-o output.png]
    python scripts/preview_geo.py <model.geo.json> --texture <tex.png> --glowmask <glow.png>

Output defaults to: docs/previews/<model_name>_4views.png
"""

from __future__ import annotations

import argparse
import json
import math
import sys
from pathlib import Path
from typing import Any

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont


# ---------------------------------------------------------------------------
# Math & Bedrock / GeckoLib transform helpers
# ---------------------------------------------------------------------------

def rotation_matrix_bedrock(rot_deg: list[float] | tuple[float, float, float]) -> np.ndarray:
    """
    Bedrock / GeckoLib Euler rotation matrix in .geo.json coordinate space,
    matching GeckoLib BakedModelFactory (x -> -x, Rz(+rz) @ Ry(-ry) @ Rx(-rx)):
    S_x @ Rz(+rz) @ Ry(-ry) @ Rx(-rx) @ S_x = Rz(-rz) @ Ry(+ry) @ Rx(-rx).
    """
    rx = math.radians(-float(rot_deg[0]))
    ry = math.radians(float(rot_deg[1]))
    rz = math.radians(-float(rot_deg[2]))

    cx, sx = math.cos(rx), math.sin(rx)
    cy, sy = math.cos(ry), math.sin(ry)
    cz, sz = math.cos(rz), math.sin(rz)

    Rx = np.array([
        [1.0, 0.0, 0.0],
        [0.0, cx, -sx],
        [0.0, sx, cx],
    ], dtype=np.float64)

    Ry = np.array([
        [cy, 0.0, sy],
        [0.0, 1.0, 0.0],
        [-sy, 0.0, cy],
    ], dtype=np.float64)

    Rz = np.array([
        [cz, -sz, 0.0],
        [sz, cz, 0.0],
        [0.0, 0.0, 1.0],
    ], dtype=np.float64)

    return Rz @ Ry @ Rx


def rotate_points_around_pivot(
    pts: np.ndarray,
    pivot: list[float] | tuple[float, float, float],
    rot_deg: list[float] | tuple[float, float, float],
) -> np.ndarray:
    if not rot_deg or (rot_deg[0] == 0 and rot_deg[1] == 0 and rot_deg[2] == 0):
        return pts
    p = np.asarray(pivot, dtype=np.float64)
    R = rotation_matrix_bedrock(rot_deg)
    return (pts - p) @ R.T + p


def rotate_uv_corners(uvs: list[tuple[float, float]], rot: int) -> list[tuple[float, float]]:
    """Rotate 4 quad UV corners [TL, TR, BR, BL] clockwise by 0/90/180/270 deg."""
    steps = (int(rot) // 90) % 4
    if steps == 0:
        return uvs
    return uvs[-steps:] + uvs[:-steps]


# ---------------------------------------------------------------------------
# Bedrock .geo.json geometry & UV extraction
# ---------------------------------------------------------------------------

def build_face_uvs_box(
    uv_origin: list[float],
    size: list[float],
    mirror: bool,
) -> dict[str, tuple[list[float], list[float], int]]:
    """Standard Bedrock box-UV layout returning {face: ([u, v], [su, sv], rot)}."""
    u, v = float(uv_origin[0]), float(uv_origin[1])
    w = math.floor(abs(float(size[0])))
    h = math.floor(abs(float(size[1])))
    d = math.floor(abs(float(size[2])))

    faces = {
        "north": ([u + d, v + d], [w, h], 0),
        "south": ([u + d + w + d, v + d], [w, h], 0),
        "east": ([u, v + d], [d, h], 0),
        "west": ([u + d + w, v + d], [d, h], 0),
        "up": ([u + d + w, v + d], [-w, -d], 0),
        "down": ([u + d + w + w, v], [-w, d], 0),
    }
    if mirror:
        # Mirror swaps east/west and flips horizontal UV direction
        east_uv, west_uv = faces["east"], faces["west"]
        faces["east"] = west_uv
        faces["west"] = east_uv
        for k, (uv0, sz, rot) in list(faces.items()):
            faces[k] = ([uv0[0] + sz[0], uv0[1]], [-sz[0], sz[1]], rot)
    return faces


def extract_triangles(geo_data: dict[str, Any]) -> tuple[list[dict[str, Any]], dict[str, Any]]:
    """
    Extracts world-space textured triangles from a Bedrock/GeckoLib .geo.json.
    Returns (triangles, metadata).
    """
    geoms = geo_data.get("minecraft:geometry", [])
    if not geoms:
        raise ValueError("No 'minecraft:geometry' entries found in .geo.json")

    geom = geoms[0]
    desc = geom.get("description", {})
    tex_w = float(desc.get("texture_width", 64))
    tex_h = float(desc.get("texture_height", 64))
    identifier = str(desc.get("identifier", "unknown"))

    bones = geom.get("bones", [])
    bone_map: dict[str, dict[str, Any]] = {b["name"]: b for b in bones if "name" in b}

    # Build ancestor chain for each bone (from bone up to root)
    def get_bone_chain(bone_name: str) -> list[dict[str, Any]]:
        chain: list[dict[str, Any]] = []
        visited: set[str] = set()
        cur = bone_name
        while cur and cur in bone_map and cur not in visited:
            visited.add(cur)
            b = bone_map[cur]
            chain.append(b)
            cur = b.get("parent")
        return chain

    triangles: list[dict[str, Any]] = []
    cube_count = 0

    for bone in bones:
        bone_name = bone.get("name", "root")
        bone_pivot = bone.get("pivot", [0.0, 0.0, 0.0])
        bone_inflate = float(bone.get("inflate", 0.0))
        bone_mirror = bool(bone.get("mirror", False))
        chain = get_bone_chain(bone_name)

        for cube in bone.get("cubes", []):
            cube_count += 1
            origin = cube.get("origin", [0.0, 0.0, 0.0])
            size = cube.get("size", [0.0, 0.0, 0.0])
            inflate = float(cube.get("inflate", bone_inflate))
            mirror = bool(cube.get("mirror", bone_mirror))

            x0 = float(origin[0]) - inflate
            y0 = float(origin[1]) - inflate
            z0 = float(origin[2]) - inflate
            x1 = float(origin[0]) + float(size[0]) + inflate
            y1 = float(origin[1]) + float(size[1]) + inflate
            z1 = float(origin[2]) + float(size[2]) + inflate

            # 8 corners of the cube before rotation
            corners = np.array([
                [x0, y0, z0],  # 0
                [x1, y0, z0],  # 1
                [x1, y1, z0],  # 2
                [x0, y1, z0],  # 3
                [x0, y0, z1],  # 4
                [x1, y0, z1],  # 5
                [x1, y1, z1],  # 6
                [x0, y1, z1],  # 7
            ], dtype=np.float64)

            # 1. Apply cube local rotation around cube pivot (or bone pivot)
            cube_rot = cube.get("rotation")
            if cube_rot:
                cube_piv = cube.get("pivot", bone_pivot)
                corners = rotate_points_around_pivot(corners, cube_piv, cube_rot)

            # 2. Apply bone chain rotations (child -> parent -> ... -> root)
            for b in chain:
                b_rot = b.get("rotation") or b.get("bind_pose_rotation")
                if b_rot:
                    b_piv = b.get("pivot", [0.0, 0.0, 0.0])
                    corners = rotate_points_around_pivot(corners, b_piv, b_rot)

            # Convert from .geo.json space to GeckoLib world space (x -> -x), matching BakedModelFactory
            # so Frontal (-Z) puts player's right (-X geo) on screen left and player's left (+X geo) on screen right.
            corners[:, 0] = -corners[:, 0]

            # Face vertex indices ordered [TL, TR, BR, BL] looking from outside in GeckoLib world space
            # matching BakedModelFactory.VertexSet + GeoQuad.build (u swapped when !mirror):
            #   north (-Z): x0 (-x0 world = screen left) -> u0, x1 (-x1 world = screen right) -> u1
            #   west (+X geo = world -X, player's left), east (-X geo = world +X, player's right)
            face_defs = {
                "north": (3, 2, 1, 0),  # -Z
                "south": (6, 7, 4, 5),  # +Z
                "west":  (2, 6, 5, 1),  # +X geo (world -X, player's left)
                "east":  (7, 3, 0, 4),  # -X geo (world +X, player's right)
                "up":    (7, 6, 2, 3),  # +Y
                "down":  (0, 1, 5, 4),  # -Y
            }

            raw_uv = cube.get("uv")
            face_uvs: dict[str, tuple[list[float], list[float], int]] = {}
            if isinstance(raw_uv, dict):
                for fname, fdata in raw_uv.items():
                    if fname in face_defs and isinstance(fdata, dict):
                        uv0 = fdata.get("uv", [0.0, 0.0])
                        uv_sz = fdata.get("uv_size", [0.0, 0.0])
                        uv_rot = int(fdata.get("uv_rotation", 0))
                        face_uvs[fname] = (uv0, uv_sz, uv_rot)
            elif isinstance(raw_uv, (list, tuple)) and len(raw_uv) >= 2:
                face_uvs = build_face_uvs_box(list(raw_uv), size, mirror)
            else:
                # Fallback full texture UV
                for fname in face_defs:
                    face_uvs[fname] = ([0.0, 0.0], [tex_w, tex_h], 0)

            for fname, (i0, i1, i2, i3) in face_defs.items():
                if fname not in face_uvs:
                    continue
                uv0, uv_sz, uv_rot = face_uvs[fname]
                if uv_sz[0] == 0 and uv_sz[1] == 0:
                    continue

                p0, p1, p2, p3 = corners[i0], corners[i1], corners[i2], corners[i3]
                # Skip degenerate faces
                e1 = p1 - p0
                e2 = p2 - p0
                n = np.cross(e1, e2)
                n_len = float(np.linalg.norm(n))
                if n_len < 1e-8:
                    continue
                normal = n / n_len

                u0 = float(uv0[0]) / tex_w
                v0 = float(uv0[1]) / tex_h
                u1 = (float(uv0[0]) + float(uv_sz[0])) / tex_w
                v1 = (float(uv0[1]) + float(uv_sz[1])) / tex_h

                uv_quad = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
                uv_quad = rotate_uv_corners(uv_quad, uv_rot)

                # Split quad into 2 triangles: (0, 1, 2) and (0, 2, 3)
                triangles.append({
                    "verts": np.array([p0, p1, p2], dtype=np.float64),
                    "uvs": np.array([uv_quad[0], uv_quad[1], uv_quad[2]], dtype=np.float64),
                    "normal": normal,
                })
                triangles.append({
                    "verts": np.array([p0, p2, p3], dtype=np.float64),
                    "uvs": np.array([uv_quad[0], uv_quad[2], uv_quad[3]], dtype=np.float64),
                    "normal": normal,
                })

    meta = {
        "identifier": identifier,
        "texture_width": int(tex_w),
        "texture_height": int(tex_h),
        "bone_count": len(bones),
        "cube_count": cube_count,
        "tri_count": len(triangles),
    }
    return triangles, meta


# ---------------------------------------------------------------------------
# Camera & Software Z-Buffer Rasterizer
# ---------------------------------------------------------------------------

def build_camera_basis(cam_pos: np.ndarray, target: np.ndarray) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
    """Returns (right, up, forward) unit vectors for a right-handed camera."""
    forward = target - cam_pos
    forward = forward / np.linalg.norm(forward)
    world_up = np.array([0.0, 1.0, 0.0], dtype=np.float64)
    if abs(np.dot(forward, world_up)) > 0.999:
        world_up = np.array([0.0, 0.0, 1.0], dtype=np.float64)
    right = np.cross(forward, world_up)
    right = right / np.linalg.norm(right)
    up = np.cross(right, forward)
    return right, up, forward


def render_view(
    triangles: list[dict[str, Any]],
    tex_rgba: np.ndarray,
    glow_rgba: np.ndarray | None,
    bounds_min: np.ndarray,
    bounds_max: np.ndarray,
    width: int,
    height: int,
    azimuth_deg: float,
    elevation_deg: float,
    perspective: bool = False,
    glow_only_mode: bool = False,
    bg_color: tuple[int, int, int] = (20, 24, 32),
) -> Image.Image:
    """
    Renders textured triangles with exact Z-buffer, directional lighting,
    and optional emissive glowmask.
    """
    center = (bounds_min + bounds_max) * 0.5
    extents = bounds_max - bounds_min
    radius = max(float(np.linalg.norm(extents)) * 0.5, 1.0)

    # Camera direction: azimuth=0 -> Front (-Z), azimuth=90 -> Left (-X), azimuth=180 -> Back (+Z)
    az = math.radians(azimuth_deg)
    el = math.radians(elevation_deg)
    cam_dir = np.array([
        -math.sin(az) * math.cos(el),
        math.sin(el),
        -math.cos(az) * math.cos(el),
    ], dtype=np.float64)

    dist = radius * 3.4
    cam_pos = center + cam_dir * dist
    right, up, forward = build_camera_basis(cam_pos, center)

    # Project all vertices once to compute tight viewport framing
    all_verts = np.vstack([t["verts"] for t in triangles])
    rel = all_verts - cam_pos
    vx = rel @ right
    vy = rel @ up
    vz = rel @ forward

    if perspective:
        fov_y = math.radians(34.0)
        focal = (height * 0.5) / math.tan(fov_y * 0.5)
        # Re-adjust camera distance so the projected model fills ~82% of viewport
        px_raw = vx / np.maximum(vz, 0.1)
        py_raw = vy / np.maximum(vz, 0.1)
        max_ndc_x = max(float(np.max(np.abs(px_raw))), 1e-4)
        max_ndc_y = max(float(np.max(np.abs(py_raw))), 1e-4)
        half_tan_y = math.tan(fov_y * 0.5)
        half_tan_x = half_tan_y * (width / height)
        fit_scale = max(max_ndc_x / half_tan_x, max_ndc_y / half_tan_y) / 0.82
        dist = dist * fit_scale
        cam_pos = center + cam_dir * dist
        rel = all_verts - cam_pos
        vx = rel @ right
        vy = rel @ up
        vz = rel @ forward
        sx_all = width * 0.5 + (vx / np.maximum(vz, 0.1)) * focal
        sy_all = height * 0.5 - (vy / np.maximum(vz, 0.1)) * focal
        # Center the projected bounding box in screen space
        dx_shift = width * 0.5 - 0.5 * (float(sx_all.min()) + float(sx_all.max()))
        dy_shift = height * 0.5 - 0.5 * (float(sy_all.min()) + float(sy_all.max()))
        ortho_scale = 1.0
    else:
        span_x = max(float(vx.max() - vx.min()), 1e-4)
        span_y = max(float(vy.max() - vy.min()), 1e-4)
        ortho_scale = min((width * 0.82) / span_x, (height * 0.82) / span_y)
        cx_cam = 0.5 * (float(vx.min()) + float(vx.max()))
        cy_cam = 0.5 * (float(vy.min()) + float(vy.max()))
        dx_shift = 0.0
        dy_shift = 0.0
        focal = 1.0

    # Key light from front-top-left relative to camera + subtle fill light
    key_light = (right * -0.45 + up * 0.65 - forward * 0.60)
    key_light /= np.linalg.norm(key_light)
    fill_light = (right * 0.55 + up * 0.25 - forward * 0.40)
    fill_light /= np.linalg.norm(fill_light)

    # Framebuffer, Z-buffer, and emissive buffer
    color_buf = np.zeros((height, width, 3), dtype=np.float32)
    color_buf[:, :, 0] = bg_color[0]
    color_buf[:, :, 1] = bg_color[1]
    color_buf[:, :, 2] = bg_color[2]
    z_buf = np.full((height, width), np.inf, dtype=np.float64)
    emissive_buf = np.zeros((height, width, 3), dtype=np.float32)

    tex_h, tex_w = tex_rgba.shape[:2]
    has_glow = glow_rgba is not None
    if has_glow:
        glow_h, glow_w = glow_rgba.shape[:2]

    for tri in triangles:
        verts = tri["verts"]
        uvs = tri["uvs"]
        normal = tri["normal"]

        r_rel = verts - cam_pos
        cx = r_rel @ right
        cy = r_rel @ up
        cz = r_rel @ forward
        if np.any(cz <= 0.05):
            continue

        if perspective:
            inv_z = 1.0 / cz
            sx = width * 0.5 + (cx * inv_z) * focal + dx_shift
            sy = height * 0.5 - (cy * inv_z) * focal + dy_shift
        else:
            inv_z = np.ones(3, dtype=np.float64)
            sx = width * 0.5 + (cx - cx_cam) * ortho_scale
            sy = height * 0.5 - (cy - cy_cam) * ortho_scale

        # Screen-space bounding box
        min_x = max(int(math.floor(float(sx.min()))), 0)
        max_x = min(int(math.ceil(float(sx.max()))), width - 1)
        min_y = max(int(math.floor(float(sy.min()))), 0)
        max_y = min(int(math.ceil(float(sy.max()))), height - 1)
        if min_x > max_x or min_y > max_y:
            continue

        x0, x1, x2 = sx[0], sx[1], sx[2]
        y0, y1, y2 = sy[0], sy[1], sy[2]
        denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
        if abs(denom) < 1e-6:
            continue
        inv_denom = 1.0 / denom

        # Shade factor (two-sided lighting so thin/hollow geometry stays readable)
        ndotl_key = abs(float(np.dot(normal, key_light)))
        ndotl_fill = abs(float(np.dot(normal, fill_light)))
        shade = 0.42 + 0.46 * ndotl_key + 0.14 * ndotl_fill
        shade = min(shade, 1.05)

        xs = np.arange(min_x, max_x + 1, dtype=np.float64) + 0.5
        ys = np.arange(min_y, max_y + 1, dtype=np.float64) + 0.5
        gx, gy = np.meshgrid(xs, ys)

        w0 = ((y1 - y2) * (gx - x2) + (x2 - x1) * (gy - y2)) * inv_denom
        w1 = ((y2 - y0) * (gx - x2) + (x0 - x2) * (gy - y2)) * inv_denom
        w2 = 1.0 - w0 - w1

        eps = -1e-4
        inside = (w0 >= eps) & (w1 >= eps) & (w2 >= eps)
        if not np.any(inside):
            continue

        iy, ix = np.nonzero(inside)
        b0 = w0[iy, ix]
        b1 = w1[iy, ix]
        b2 = w2[iy, ix]

        if perspective:
            interp_inv_z = b0 * inv_z[0] + b1 * inv_z[1] + b2 * inv_z[2]
            depth = 1.0 / interp_inv_z
            u_val = (b0 * uvs[0, 0] * inv_z[0] + b1 * uvs[1, 0] * inv_z[1] + b2 * uvs[2, 0] * inv_z[2]) * depth
            v_val = (b0 * uvs[0, 1] * inv_z[0] + b1 * uvs[1, 1] * inv_z[1] + b2 * uvs[2, 1] * inv_z[2]) * depth
        else:
            depth = b0 * cz[0] + b1 * cz[1] + b2 * cz[2]
            u_val = b0 * uvs[0, 0] + b1 * uvs[1, 0] + b2 * uvs[2, 0]
            v_val = b0 * uvs[0, 1] + b1 * uvs[1, 1] + b2 * uvs[2, 1]

        py = iy + min_y
        px = ix + min_x

        # Z-buffer test
        z_pass = depth < z_buf[py, px]
        if not np.any(z_pass):
            continue

        py = py[z_pass]
        px = px[z_pass]
        depth = depth[z_pass]
        u_val = u_val[z_pass]
        v_val = v_val[z_pass]

        # Nearest-neighbor pixel-art texture sampling
        tu = np.clip(np.floor(u_val * tex_w).astype(np.int32), 0, tex_w - 1)
        tv = np.clip(np.floor(v_val * tex_h).astype(np.int32), 0, tex_h - 1)
        sampled = tex_rgba[tv, tu]  # (N, 4) uint8

        # Alpha cutout
        opaque = sampled[:, 3] >= 16
        if not np.any(opaque):
            continue

        py = py[opaque]
        px = px[opaque]
        depth = depth[opaque]
        sampled = sampled[opaque]
        u_val = u_val[opaque]
        v_val = v_val[opaque]

        z_buf[py, px] = depth

        if glow_only_mode:
            # Dimmed silhouette so the artist can see where glowing pixels sit on the model
            lum = (0.299 * sampled[:, 0] + 0.587 * sampled[:, 1] + 0.114 * sampled[:, 2]) * 0.20 * shade
            rgb = np.stack([lum, lum * 1.05, lum * 1.18], axis=-1)
        else:
            rgb = sampled[:, :3].astype(np.float32) * shade

        if has_glow:
            gu = np.clip(np.floor(u_val * glow_w).astype(np.int32), 0, glow_w - 1)
            gv = np.clip(np.floor(v_val * glow_h).astype(np.int32), 0, glow_h - 1)
            g_samp = glow_rgba[gv, gu]
            g_alpha = g_samp[:, 3].astype(np.float32) / 255.0
            g_mask = g_alpha > 0.04
            if np.any(g_mask):
                ga = g_alpha[g_mask, None]
                g_rgb = g_samp[g_mask, :3].astype(np.float32)
                # Emissive pixels override shading at full brightness
                rgb[g_mask] = rgb[g_mask] * (1.0 - ga) + g_rgb * ga
                emissive_buf[py[g_mask], px[g_mask]] = g_rgb * ga

        color_buf[py, px] = np.clip(rgb, 0.0, 255.0)

    img = Image.fromarray(color_buf.astype(np.uint8), mode="RGB")

    # Subtle emissive bloom halo for glowing pixels
    if has_glow and float(emissive_buf.max()) > 1.0:
        em_img = Image.fromarray(np.clip(emissive_buf, 0, 255).astype(np.uint8), mode="RGB")
        bloom = em_img.filter(ImageFilter.GaussianBlur(radius=3.5 if not glow_only_mode else 2.5))
        base_arr = np.asarray(img, dtype=np.float32)
        bloom_arr = np.asarray(bloom, dtype=np.float32)
        boost = 0.55 if not glow_only_mode else 0.75
        out_arr = np.clip(base_arr + bloom_arr * boost, 0.0, 255.0).astype(np.uint8)
        img = Image.fromarray(out_arr, mode="RGB")

    return img


# ---------------------------------------------------------------------------
# Auto-discovery & Composite 4-View Sheet
# ---------------------------------------------------------------------------

def load_font(size: int) -> ImageFont.FreeTypeFont | ImageFont.ImageFont:
    candidates = [
        "C:/Windows/Fonts/consolab.ttf",
        "C:/Windows/Fonts/segoeui.ttf",
        "C:/Windows/Fonts/arial.ttf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSansMono-Bold.ttf",
    ]
    for path in candidates:
        if Path(path).is_file():
            try:
                return ImageFont.truetype(path, size=size)
            except OSError:
                continue
    return ImageFont.load_default()


def auto_discover_texture(geo_path: Path) -> Path | None:
    """Attempts to find matching .png texture in sibling assets/.../textures/ tree."""
    stem = geo_path.name.replace(".geo.json", "")
    parts = list(geo_path.parts)
    if "geo" in parts:
        idx = len(parts) - 1 - parts[::-1].index("geo")
        tex_root = Path(*parts[:idx]) / "textures"
        if tex_root.is_dir():
            sub_dir = Path(*parts[idx + 1:-1])
            direct = tex_root / sub_dir / f"{stem}.png"
            if direct.is_file():
                return direct
            for match in tex_root.rglob(f"{stem}.png"):
                return match
    local = geo_path.parent / f"{stem}.png"
    return local if local.is_file() else None


def auto_discover_glowmask(tex_path: Path | None) -> Path | None:
    if tex_path is None:
        return None
    cand = tex_path.with_name(f"{tex_path.stem}_glowmask.png")
    return cand if cand.is_file() else None


def render_4views(
    geo_path: Path,
    tex_path: Path | None,
    glow_path: Path | None,
    out_path: Path,
    panel_size: int = 560,
) -> int:
    geo_data = json.loads(geo_path.read_text(encoding="utf-8"))
    triangles, meta = extract_triangles(geo_data)
    if not triangles:
        print(f"[ERROR] No renderable triangles found in {geo_path}")
        return 1

    # Load base texture (or checkerboard fallback if truly missing)
    if tex_path and tex_path.is_file():
        tex_img = Image.open(tex_path).convert("RGBA")
        tex_rgba = np.asarray(tex_img, dtype=np.uint8)
        tex_label = tex_path.name
    else:
        print("[WARN] No texture provided/found; using UV checkerboard fallback.")
        tw, th = meta["texture_width"], meta["texture_height"]
        yy, xx = np.indices((th, tw))
        chk = ((xx // 4 + yy // 4) % 2)
        tex_rgba = np.zeros((th, tw, 4), dtype=np.uint8)
        tex_rgba[chk == 0] = [190, 90, 210, 255]
        tex_rgba[chk == 1] = [40, 40, 48, 255]
        tex_label = "FALLBACK_CHECKER"

    glow_rgba: np.ndarray | None = None
    glow_pixel_count = 0
    if glow_path and glow_path.is_file():
        glow_img = Image.open(glow_path).convert("RGBA")
        glow_rgba = np.asarray(glow_img, dtype=np.uint8)
        glow_pixel_count = int(np.sum(glow_rgba[:, :, 3] >= 16))

    all_verts = np.vstack([t["verts"] for t in triangles])
    bounds_min = all_verts.min(axis=0)
    bounds_max = all_verts.max(axis=0)
    dims = bounds_max - bounds_min

    bg_panel = (18, 22, 30)
    bg_sheet = (11, 14, 20)
    border_col = (44, 54, 72)

    # 4 required views: Frontal, Lateral (player's left = +X geo), Trasera, Perspectiva 3/4
    view_specs = [
        ("FRONTAL (-Z)", 0.0, 4.0, False),
        ("LATERAL (IZQ +X)", 90.0, 4.0, False),
        ("TRASERA (+Z)", 180.0, 4.0, False),
        ("PERSPECTIVA 3/4", 36.0, 18.0, True),
    ]

    rendered_panels: list[tuple[str, Image.Image]] = []
    for title, az, el, persp in view_specs:
        img = render_view(
            triangles=triangles,
            tex_rgba=tex_rgba,
            glow_rgba=glow_rgba,
            bounds_min=bounds_min,
            bounds_max=bounds_max,
            width=panel_size,
            height=panel_size,
            azimuth_deg=az,
            elevation_deg=el,
            perspective=persp,
            glow_only_mode=False,
            bg_color=bg_panel,
        )
        rendered_panels.append((title, img))

    # If glowmask is present, render a crisp glowmask verification inset on the 3/4 panel
    if glow_rgba is not None:
        inset_sz = int(panel_size * 0.34)
        glow_inset = render_view(
            triangles=triangles,
            tex_rgba=tex_rgba,
            glow_rgba=glow_rgba,
            bounds_min=bounds_min,
            bounds_max=bounds_max,
            width=inset_sz,
            height=inset_sz,
            azimuth_deg=36.0,
            elevation_deg=18.0,
            perspective=True,
            glow_only_mode=True,
            bg_color=(8, 10, 16),
        )
        p34 = rendered_panels[3][1].copy()
        pad = 12
        ix = panel_size - inset_sz - pad
        iy = panel_size - inset_sz - pad
        p34.paste(glow_inset, (ix, iy))
        d34 = ImageDraw.Draw(p34)
        f_small = load_font(12)
        d34.rectangle([ix, iy, ix + inset_sz, iy + 20], fill=(10, 16, 26))
        d34.text((ix + 6, iy + 3), f"GLOWMASK ({glow_pixel_count} px)", fill=(92, 235, 255), font=f_small)
        d34.rectangle([ix - 1, iy - 1, ix + inset_sz, iy + inset_sz], outline=(92, 235, 255), width=2)
        rendered_panels[3] = (rendered_panels[3][0], p34)

    # Compose 2x2 sheet with header bar
    margin = 18
    gap = 14
    header_h = 62
    label_h = 28

    sheet_w = margin * 2 + panel_size * 2 + gap
    sheet_h = header_h + margin + (panel_size + label_h) * 2 + gap + margin
    sheet = Image.new("RGB", (sheet_w, sheet_h), bg_sheet)
    draw = ImageDraw.Draw(sheet)

    font_title = load_font(20)
    font_sub = load_font(13)
    font_label = load_font(14)

    # Header bar
    draw.rectangle([0, 0, sheet_w, header_h], fill=(15, 20, 29))
    draw.line([0, header_h - 1, sheet_w, header_h - 1], fill=(54, 72, 98), width=2)

    title_text = f"{geo_path.name}  ({meta['identifier']})"
    draw.text((margin, 10), title_text, fill=(92, 235, 255), font=font_title)

    glow_status = f"Glowmask: {glow_path.name} ({glow_pixel_count} px)" if glow_rgba is not None else "Glowmask: none"
    sub_text = (
        f"Bones: {meta['bone_count']}  |  Cubes: {meta['cube_count']}  |  "
        f"Size: {dims[0]:.1f}x{dims[1]:.1f}x{dims[2]:.1f}px  |  "
        f"Tex: {tex_label} ({tex_rgba.shape[1]}x{tex_rgba.shape[0]})  |  {glow_status}"
    )
    draw.text((margin, 38), sub_text, fill=(182, 198, 220), font=font_sub)

    positions = [
        (0, 0),
        (1, 0),
        (0, 1),
        (1, 1),
    ]
    for idx, (label, panel_img) in enumerate(rendered_panels):
        col, row = positions[idx]
        x = margin + col * (panel_size + gap)
        y = header_h + margin + row * (panel_size + label_h + gap)

        # Label strip
        draw.rectangle([x, y, x + panel_size, y + label_h], fill=(24, 30, 42))
        draw.text((x + 10, y + 6), label, fill=(228, 236, 248), font=font_label)

        # Panel image
        sheet.paste(panel_img, (x, y + label_h))

        # Crisp frame border
        draw.rectangle(
            [x, y, x + panel_size, y + label_h + panel_size],
            outline=border_col,
            width=1,
        )

    out_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path, format="PNG")
    print(f"[OK] Saved 4-view textured preview to {out_path}")
    return 0


def parse_args(argv: list[str]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Render a textured 4-view preview (Frontal, Lateral, Trasera, Perspectiva 3/4) for a GeckoLib .geo.json model."
    )
    parser.add_argument("geo", help="Path to .geo.json model file")
    parser.add_argument("texture_pos", nargs="?", default=None, help="Optional positional path to .png texture")
    parser.add_argument("glowmask_pos", nargs="?", default=None, help="Optional positional path to _glowmask.png")
    parser.add_argument("-t", "--texture", dest="texture_opt", default=None, help="Path to .png texture")
    parser.add_argument("-g", "--glowmask", dest="glowmask_opt", default=None, help="Path to _glowmask.png")
    parser.add_argument("--no-glowmask", action="store_true", help="Disable auto-discovery of _glowmask.png")
    parser.add_argument("-o", "--output", default=None, help="Output PNG path (default: docs/previews/<name>_4views.png)")
    parser.add_argument("--size", type=int, default=560, help="Per-view panel size in pixels (default: 560)")
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    args = parse_args(sys.argv[1:] if argv is None else argv)

    geo_path = Path(args.geo).resolve()
    if not geo_path.is_file():
        print(f"[ERROR] Model file not found: {geo_path}")
        return 1

    tex_arg = args.texture_opt or args.texture_pos
    tex_path = Path(tex_arg).resolve() if tex_arg else auto_discover_texture(geo_path)

    glow_arg = args.glowmask_opt or args.glowmask_pos
    if args.no_glowmask:
        glow_path = None
    elif glow_arg:
        glow_path = Path(glow_arg).resolve()
    else:
        glow_path = auto_discover_glowmask(tex_path)

    model_name = geo_path.name.replace(".geo.json", "")
    if args.output:
        out_path = Path(args.output).resolve()
    else:
        repo_root = Path(__file__).resolve().parent.parent
        out_path = repo_root / "docs" / "previews" / f"{model_name}_4views.png"

    return render_4views(
        geo_path=geo_path,
        tex_path=tex_path,
        glow_path=glow_path,
        out_path=out_path,
        panel_size=args.size,
    )


if __name__ == "__main__":
    sys.exit(main())
