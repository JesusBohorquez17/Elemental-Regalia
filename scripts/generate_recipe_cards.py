#!/usr/bin/env python3
"""
Generate 3x3 Minecraft-style crafting table recipe cards for Elemental Regalia.

Reads the 6 recipe JSON files from:
  src/main/resources/data/elemental_regalia/recipe/
Loads mod item textures from:
  src/main/resources/assets/elemental_regalia/textures/item/
Loads vanilla Minecraft textures directly from the Minecraft 1.21.4 client JAR in:
  .gradle/ or C:\\Users\\jesus\\.gradle\\caches\\fabric-loom
Saves crisp pixel-art PNG cards to:
  docs/recipes/
"""

from __future__ import annotations

import io
import json
import os
import zipfile
from pathlib import Path
from typing import Dict, List, Optional, Tuple

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
RECIPE_DIR = ROOT / "src" / "main" / "resources" / "data" / "elemental_regalia" / "recipe"
MOD_TEXTURE_DIR = ROOT / "src" / "main" / "resources" / "assets" / "elemental_regalia" / "textures" / "item"
OUTPUT_DIR = ROOT / "docs" / "recipes"

RECIPES = [
    ("gale_core", "Núcleo de Vendaval"),
    ("typhoon_whisper", "Susurro de Tifón"),
    ("wind_ronin_helmet", "Kasa del Ronin del Vendaval"),
    ("wind_ronin_chestplate", "Haori del Ronin del Vendaval"),
    ("wind_ronin_leggings", "Hakama del Ronin del Vendaval"),
    ("wind_ronin_boots", "Tabi del Ronin del Vendaval"),
]

# Color palette (Dark Minecraft-inspired slate GUI with subtle wind-cyan accents)
BG_OUTER = (24, 28, 36, 255)
PANEL_BG = (42, 47, 58, 255)
PANEL_HIGHLIGHT = (68, 76, 92, 255)
PANEL_SHADOW = (18, 21, 28, 255)

SLOT_BG = (28, 32, 40, 255)
SLOT_SHADOW = (15, 18, 24, 255)
SLOT_HIGHLIGHT = (62, 70, 86, 255)

RESULT_BG = (24, 34, 44, 255)
RESULT_ACCENT = (86, 204, 224, 255)

TITLE_COLOR = (236, 244, 252, 255)
SUBTITLE_COLOR = (138, 208, 224, 255)
ARROW_COLOR = (160, 174, 194, 255)
ARROW_SHADOW = (20, 24, 32, 255)


def load_font(size: int, bold: bool = False) -> ImageFont.ImageFont:
    """Load a crisp system font with fallback to Pillow's default font."""
    candidates = []
    if bold:
        candidates.extend([
            r"C:\Windows\Fonts\segoeuib.ttf",
            r"C:\Windows\Fonts\arialbd.ttf",
            r"C:\Windows\Fonts\consolab.ttf",
        ])
    else:
        candidates.extend([
            r"C:\Windows\Fonts\segoeui.ttf",
            r"C:\Windows\Fonts\arial.ttf",
            r"C:\Windows\Fonts\consola.ttf",
        ])
    for font_path in candidates:
        if os.path.exists(font_path):
            try:
                return ImageFont.truetype(font_path, size)
            except OSError:
                continue
    return ImageFont.load_default()


def find_minecraft_jars() -> List[Path]:
    """Locate Minecraft 1.21.4 client JARs in local .gradle or global Gradle cache."""
    search_roots = [
        Path(r"C:\Users\jesus\.gradle\caches\fabric-loom\1.21.4"),
        Path.home() / ".gradle" / "caches" / "fabric-loom" / "1.21.4",
        ROOT / ".gradle",
    ]
    preferred_names = (
        "minecraft-client.jar",
        "minecraft-client-only.jar",
        "minecraft-merged.jar",
    )
    found: List[Path] = []
    seen = set()

    for base in search_roots:
        if not base.exists():
            continue
        for name in preferred_names:
            direct = base / name
            if direct.is_file() and str(direct) not in seen:
                found.append(direct)
                seen.add(str(direct))
        for jar in base.rglob("*.jar"):
            lower = jar.name.lower()
            if ("minecraft-client" in lower or "minecraft-merged" in lower) and str(jar) not in seen:
                found.append(jar)
                seen.add(str(jar))
    return found


class TextureLoader:
    """Loads mod item textures and vanilla Minecraft textures with safe fallback."""

    def __init__(self, mc_jars: List[Path]) -> None:
        self.mc_jars = mc_jars
        self._zips: List[zipfile.ZipFile] = []
        for jar in mc_jars:
            try:
                self._zips.append(zipfile.ZipFile(jar, "r"))
            except (OSError, zipfile.BadZipFile):
                continue
        self._cache: Dict[str, Image.Image] = {}

    def close(self) -> None:
        for zf in self._zips:
            try:
                zf.close()
            except OSError:
                pass
        self._zips.clear()

    @staticmethod
    def _first_frame(img: Image.Image) -> Image.Image:
        """If a texture is a vertical animation strip (e.g. 16x64), take the top square frame."""
        img = img.convert("RGBA")
        w, h = img.size
        if w > 0 and h > w and h % w == 0:
            return img.crop((0, 0, w, w))
        return img

    @staticmethod
    def _make_fallback_icon(item_id: str) -> Image.Image:
        """Draw a clean pixel-art placeholder badge if a texture cannot be found."""
        size = 48
        img = Image.new("RGBA", (size, size), (48, 56, 70, 255))
        draw = ImageDraw.Draw(img)
        draw.rectangle([0, 0, size - 1, size - 1], outline=(110, 128, 152, 255), width=2)
        short = item_id.split(":")[-1].replace("_", " ").upper()
        parts = short.split()
        label = "".join(p[0] for p in parts[:3]) if len(parts) > 1 else short[:4]
        font = load_font(13, bold=True)
        bbox = draw.textbbox((0, 0), label, font=font)
        tw, th = bbox[2] - bbox[0], bbox[3] - bbox[1]
        draw.text(((size - tw) // 2, (size - th) // 2 - 1), label, fill=(230, 240, 250, 255), font=font)
        return img

    def get_texture(self, item_id: str, target_size: int = 48) -> Image.Image:
        cache_key = f"{item_id}@{target_size}"
        if cache_key in self._cache:
            return self._cache[cache_key]

        raw: Optional[Image.Image] = None
        if ":" in item_id:
            namespace, name = item_id.split(":", 1)
        else:
            namespace, name = "minecraft", item_id

        if namespace == "elemental_regalia":
            # Prefer explicit _icon.png (e.g., typhoon_whisper_icon.png) over 3D model texture sheets
            for candidate_name in (f"{name}_icon.png", f"{name}.png"):
                path = MOD_TEXTURE_DIR / candidate_name
                if path.is_file():
                    raw = self._first_frame(Image.open(path))
                    break
        elif namespace == "minecraft":
            candidates = [
                f"assets/minecraft/textures/item/{name}.png",
                f"assets/minecraft/textures/block/{name}.png",
            ]
            for zf in self._zips:
                for entry in candidates:
                    try:
                        data = zf.read(entry)
                        raw = self._first_frame(Image.open(io.BytesIO(data)))
                        break
                    except KeyError:
                        continue
                if raw is not None:
                    break

        if raw is None:
            print(f"[WARN] Texture not found for '{item_id}', using fallback icon.")
            scaled = self._make_fallback_icon(item_id)
            if scaled.size != (target_size, target_size):
                scaled = scaled.resize((target_size, target_size), Image.NEAREST)
        else:
            # Preserve aspect ratio within target_size using crisp NEAREST scaling
            w, h = raw.size
            scale = min(target_size / w, target_size / h)
            new_w = max(1, int(round(w * scale)))
            new_h = max(1, int(round(h * scale)))
            resized = raw.resize((new_w, new_h), Image.NEAREST)
            scaled = Image.new("RGBA", (target_size, target_size), (0, 0, 0, 0))
            scaled.paste(resized, ((target_size - new_w) // 2, (target_size - new_h) // 2), resized)

        self._cache[cache_key] = scaled
        return scaled


def draw_beveled_panel(
    draw: ImageDraw.ImageDraw,
    box: Tuple[int, int, int, int],
    fill: Tuple[int, int, int, int],
    top_left: Tuple[int, int, int, int],
    bottom_right: Tuple[int, int, int, int],
    border: int = 3,
) -> None:
    x0, y0, x1, y1 = box
    draw.rectangle([x0, y0, x1, y1], fill=fill)
    for i in range(border):
        draw.line([(x0 + i, y0 + i), (x1 - i, y0 + i)], fill=top_left)
        draw.line([(x0 + i, y0 + i), (x0 + i, y1 - i)], fill=top_left)
        draw.line([(x0 + i, y1 - i), (x1 - i, y1 - i)], fill=bottom_right)
        draw.line([(x1 - i, y0 + i), (x1 - i, y1 - i)], fill=bottom_right)


def draw_arrow(draw: ImageDraw.ImageDraw, cx: int, cy: int) -> None:
    """Draw a crisp Minecraft-style right-pointing crafting arrow centered at (cx, cy)."""
    shaft = [cx - 24, cy - 6, cx + 2, cy + 6]
    head = [(cx + 2, cy - 16), (cx + 24, cy), (cx + 2, cy + 16)]

    # Subtle drop shadow
    draw.rectangle([shaft[0] + 2, shaft[1] + 2, shaft[2] + 2, shaft[3] + 2], fill=ARROW_SHADOW)
    draw.polygon([(x + 2, y + 2) for x, y in head], fill=ARROW_SHADOW)

    # Main arrow
    draw.rectangle(shaft, fill=ARROW_COLOR)
    draw.polygon(head, fill=ARROW_COLOR)


def render_recipe_card(
    recipe_data: dict,
    title: str,
    loader: TextureLoader,
) -> Image.Image:
    """Render a single 3x3 crafting recipe card."""
    width = 480
    height = 300
    img = Image.new("RGBA", (width, height), BG_OUTER)
    draw = ImageDraw.Draw(img)

    # Outer beveled container
    draw_beveled_panel(
        draw,
        (6, 6, width - 7, height - 7),
        PANEL_BG,
        PANEL_HIGHLIGHT,
        PANEL_SHADOW,
        border=3,
    )

    # Title bar
    title_font = load_font(20, bold=True)
    sub_font = load_font(12, bold=False)

    draw.text((24, 18), title, fill=TITLE_COLOR, font=title_font)
    draw.text((24, 44), "Mesa de Crafteo  •  Elemental Regalia", fill=SUBTITLE_COLOR, font=sub_font)
    draw.line([(24, 65), (width - 24, 65)], fill=(62, 70, 86, 255), width=2)

    # 3x3 crafting grid
    slot_size = 62
    slot_gap = 6
    grid_x = 32
    grid_y = 82

    pattern: List[str] = recipe_data.get("pattern", [])
    key: Dict[str, str] = recipe_data.get("key", {})

    # Normalize pattern to 3x3
    rows = [row.ljust(3)[:3] for row in (pattern + ["   ", "   ", "   "])[:3]]

    for r in range(3):
        for c in range(3):
            sx = grid_x + c * (slot_size + slot_gap)
            sy = grid_y + r * (slot_size + slot_gap)
            draw_beveled_panel(
                draw,
                (sx, sy, sx + slot_size - 1, sy + slot_size - 1),
                SLOT_BG,
                SLOT_SHADOW,
                SLOT_HIGHLIGHT,
                border=2,
            )
            symbol = rows[r][c]
            if symbol != " " and symbol in key:
                ingredient = key[symbol]
                if isinstance(ingredient, dict):
                    item_id = ingredient.get("item") or ingredient.get("id") or ""
                else:
                    item_id = str(ingredient)
                if item_id:
                    icon = loader.get_texture(item_id, target_size=48)
                    ix = sx + (slot_size - 48) // 2
                    iy = sy + (slot_size - 48) // 2
                    img.paste(icon, (ix, iy), icon)

    # Arrow between 3x3 grid and result slot
    grid_right = grid_x + 3 * slot_size + 2 * slot_gap
    grid_center_y = grid_y + (3 * slot_size + 2 * slot_gap) // 2
    arrow_cx = grid_right + 50
    draw_arrow(draw, arrow_cx, grid_center_y)

    # Result slot (larger, highlighted with wind-cyan accent frame)
    result_size = 84
    rx = arrow_cx + 46
    ry = grid_center_y - result_size // 2

    # Accent outer glow border
    draw.rectangle(
        [rx - 3, ry - 3, rx + result_size + 2, ry + result_size + 2],
        outline=RESULT_ACCENT,
        width=2,
    )
    draw_beveled_panel(
        draw,
        (rx, ry, rx + result_size - 1, ry + result_size - 1),
        RESULT_BG,
        SLOT_SHADOW,
        SLOT_HIGHLIGHT,
        border=2,
    )

    result_obj = recipe_data.get("result", {})
    result_id = result_obj.get("id", "")
    result_count = int(result_obj.get("count", 1))
    if result_id:
        res_icon = loader.get_texture(result_id, target_size=64)
        img.paste(
            res_icon,
            (rx + (result_size - 64) // 2, ry + (result_size - 64) // 2),
            res_icon,
        )
    if result_count > 1:
        count_font = load_font(16, bold=True)
        count_str = str(result_count)
        draw.text((rx + result_size - 18, ry + result_size - 22), count_str, fill=(0, 0, 0, 255), font=count_font)
        draw.text((rx + result_size - 19, ry + result_size - 23), count_str, fill=(255, 255, 255, 255), font=count_font)

    return img


def main() -> None:
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    mc_jars = find_minecraft_jars()
    print(f"Found {len(mc_jars)} Minecraft JAR(s):")
    for jar in mc_jars[:4]:
        print(f"  - {jar}")

    loader = TextureLoader(mc_jars)
    try:
        for recipe_name, display_title in RECIPES:
            recipe_path = RECIPE_DIR / f"{recipe_name}.json"
            if not recipe_path.is_file():
                raise FileNotFoundError(f"Recipe JSON not found: {recipe_path}")

            with recipe_path.open("r", encoding="utf-8") as f:
                recipe_data = json.load(f)

            card = render_recipe_card(recipe_data, display_title, loader)
            out_path = OUTPUT_DIR / f"{recipe_name}.png"
            card.save(out_path, "PNG")
            print(f"[OK] Generated {out_path.relative_to(ROOT)} ({out_path.stat().st_size} bytes)")
    finally:
        loader.close()


if __name__ == "__main__":
    main()
