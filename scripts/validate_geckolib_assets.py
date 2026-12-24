#!/usr/bin/env python3
"""
validate_geckolib_assets.py - Validates GeckoLib 4 .geo.json, .animation.json,
required GeoArmorRenderer armor bones, and *_glowmask.png texture pairs.
"""

from __future__ import annotations

import json
import struct
import sys
from pathlib import Path

MOD_ID = "elemental_regalia"
ROOT = Path(__file__).resolve().parent.parent
ASSETS_DIR = ROOT / "src" / "main" / "resources" / "assets" / MOD_ID
GEO_DIR = ASSETS_DIR / "geo"
ANIM_DIR = ASSETS_DIR / "animations"
TEX_DIR = ASSETS_DIR / "textures"

REQUIRED_ARMOR_BONES = {
    "armorHead",
    "armorBody",
    "armorRightArm",
    "armorLeftArm",
    "armorRightLeg",
    "armorLeftLeg",
    "armorRightBoot",
    "armorLeftBoot",
}


def read_png_dimensions(path: Path) -> tuple[int, int] | None:
    """Reads PNG width/height directly from the IHDR header (no Pillow required)."""
    try:
        with path.open("rb") as fh:
            header = fh.read(24)
        if len(header) < 24 or header[:8] != b"\x89PNG\r\n\x1a\n" or header[12:16] != b"IHDR":
            return None
        width, height = struct.unpack(">II", header[16:24])
        return width, height
    except OSError:
        return None


def validate_geo_file(path: Path, errors: list[str]) -> None:
    rel = path.relative_to(ROOT)
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except json.JSONDecodeError as exc:
        errors.append(f"JSON SYNTAX ERROR in {rel}: {exc}")
        return

    geometries = data.get("minecraft:geometry")
    if not isinstance(geometries, list) or not geometries:
        errors.append(f"INVALID GEO in {rel}: missing non-empty 'minecraft:geometry' array")
        return

    all_bone_names: set[str] = set()
    for idx, geo in enumerate(geometries):
        if not isinstance(geo, dict):
            errors.append(f"INVALID GEO in {rel}: geometry[{idx}] is not an object")
            continue
        bones = geo.get("bones")
        if not isinstance(bones, list) or not bones:
            errors.append(f"INVALID GEO in {rel}: geometry[{idx}] has no 'bones'")
            continue
        for bone in bones:
            if isinstance(bone, dict) and isinstance(bone.get("name"), str):
                all_bone_names.add(bone["name"])

    # Armor models must expose GeckoLib GeoArmorRenderer's standard armor* root bones
    if "armor" in path.parts:
        missing_bones = sorted(REQUIRED_ARMOR_BONES - all_bone_names)
        if missing_bones:
            errors.append(
                f"MISSING ARMOR BONES in {rel}: {', '.join(missing_bones)}"
            )


def validate_animation_file(path: Path, errors: list[str]) -> None:
    rel = path.relative_to(ROOT)
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except json.JSONDecodeError as exc:
        errors.append(f"JSON SYNTAX ERROR in {rel}: {exc}")
        return

    animations = data.get("animations")
    if not isinstance(animations, dict) or not animations:
        errors.append(f"INVALID ANIMATION in {rel}: missing non-empty 'animations' object")
        return

    # Armor animations must NEVER keyframe standard GeoArmorRenderer limb bones
    if "armor" in path.name:
        for anim_name, anim_body in animations.items():
            if not isinstance(anim_body, dict):
                continue
            anim_bones = anim_body.get("bones")
            if not isinstance(anim_bones, dict):
                continue
            forbidden = sorted(REQUIRED_ARMOR_BONES.intersection(anim_bones.keys()))
            if forbidden:
                errors.append(
                    f"FORBIDDEN ARMOR LIMB KEYFRAMES in {rel} ({anim_name}): {', '.join(forbidden)}"
                )


def validate_glowmasks(errors: list[str]) -> int:
    if not TEX_DIR.is_dir():
        return 0

    glowmasks = sorted(TEX_DIR.rglob("*_glowmask.png"))
    for glow_path in glowmasks:
        base_name = glow_path.name.removesuffix("_glowmask.png") + ".png"
        base_path = glow_path.with_name(base_name)
        if not base_path.is_file():
            errors.append(
                f"ORPHAN GLOWMASK: {glow_path.relative_to(ROOT)} has no base texture {base_path.relative_to(ROOT)}"
            )
            continue

        glow_dim = read_png_dimensions(glow_path)
        base_dim = read_png_dimensions(base_path)
        if glow_dim is None:
            errors.append(f"INVALID PNG: {glow_path.relative_to(ROOT)}")
        if base_dim is None:
            errors.append(f"INVALID PNG: {base_path.relative_to(ROOT)}")
        if glow_dim and base_dim and glow_dim != base_dim:
            errors.append(
                f"DIMENSION MISMATCH: {glow_path.relative_to(ROOT)} is {glow_dim} "
                f"but {base_path.relative_to(ROOT)} is {base_dim}"
            )
    return len(glowmasks)


def main() -> int:
    errors: list[str] = []

    geo_files = sorted(GEO_DIR.rglob("*.geo.json")) if GEO_DIR.is_dir() else []
    anim_files = sorted(ANIM_DIR.rglob("*.animation.json")) if ANIM_DIR.is_dir() else []

    for geo in geo_files:
        validate_geo_file(geo, errors)

    for anim in anim_files:
        validate_animation_file(anim, errors)

    glow_count = validate_glowmasks(errors)

    if errors:
        print(f"[FAIL] GeckoLib asset validation failed ({len(errors)} issue(s)):")
        for err in errors:
            print(f"  - {err}")
        return 1

    print(
        f"[OK] GeckoLib validation passed "
        f"(geo={len(geo_files)}, animations={len(anim_files)}, glowmasks={glow_count})."
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
