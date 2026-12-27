#!/usr/bin/env python3
"""
Generate 3x3 Minecraft-style crafting table recipe cards for Elemental Regalia.

Reads ALL recipe JSON files from:
  src/main/resources/data/elemental_regalia/recipe/*.json
Reads translated Spanish item names from:
  src/main/resources/assets/elemental_regalia/lang/es_es.json
Loads mod item sprites from:
  src/main/resources/assets/elemental_regalia/textures/item/
Extracts vanilla Minecraft sprites directly from the Minecraft 1.21.4 client JAR in:
  .gradle/loom-cache/ or ~/.gradle/caches/fabric-loom/
Saves crisp pixel-art PNG cards to:
  docs/recipes/<recipe_id>.png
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
LANG_ES_PATH = ROOT / "src" / "main" / "resources" / "assets" / "elemental_regalia" / "lang" / "es_es.json"
MOD_TEXTURE_DIR = ROOT / "src" / "main" / "resources" / "assets" / "elemental_regalia" / "textures" / "item"
OUTPUT_DIR = ROOT / "docs" / "recipes"

# Palette requested for GitHub recipe cards
PANEL_BG = (0x46, 0x4F, 0x5E, 255)        # #464F5E dark blue-gray background
OUTER_BORDER = (0x64, 0x70, 0x82, 255)    # #647082 subtle outer border
DIVIDER_COLOR = (0x64, 0x70, 0x82, 180)

SLOT_BG = (0x33, 0x3B, 0x47, 255)         # #333B47 dark slot interior
SLOT_BEVEL_DARK = (0x23, 0x29, 0x33, 255)
SLOT_BEVEL_LIGHT = (0x54, 0x60, 0x72, 255)

TITLE_COLOR = (255, 255, 255, 255)
SUBTITLE_COLOR = (203, 213, 225, 255)
ARROW_COLOR = (248, 250, 252, 255)
ARROW_SHADOW = (0x25, 0x2C, 0x36, 200)

# Elemental set accent colors for the result slot border
ACCENT_WIND = (0x7D, 0xD3, 0xFC, 255)     # #7DD3FC cyan (Set 1 - Ronin)
ACCENT_STORM_BLUE = (0x60, 0xA5, 0xFA, 255)  # #60A5FA electric blue (Set 2 - Jarl)
ACCENT_STORM_GOLD = (0xFA, 0xCC, 0x15, 255)  # #FACC15 electric gold (Set 2 - Jarl)
ACCENT_EMBER = (0xFB, 0x92, 0x3C, 255)    # #FB923C ember orange (Set 3 - Montaraz)
ACCENT_DEFAULT = (0x94, 0xA3, 0xB8, 255)

# Explicit vanilla texture name aliases where the item ID differs from the texture filename
VANILLA_TEXTURE_ALIASES: Dict[str, List[str]] = {
    "magma_block": ["assets/minecraft/textures/block/magma.png"],
    "lightning_rod": ["assets/minecraft/textures/block/lightning_rod.png"],
    "dark_oak_log": ["assets/minecraft/textures/block/dark_oak_log.png"],
}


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
    """Locate Minecraft 1.21.4 client/merged JARs in local .gradle/loom-cache or global Gradle cache."""
    search_roots = [
        ROOT / ".gradle" / "loom-cache",
        Path.home() / ".gradle" / "caches" / "fabric-loom",
        ROOT / ".gradle",
    ]
    found: List[Path] = []
    seen = set()

    for base in search_roots:
        if not base.exists():
            continue
        for jar in base.rglob("*1.21.4*.jar"):
            lower = jar.name.lower()
            if (
                "minecraft-client" in lower
                or "minecraft-merged" in lower
                or "minecraft-clientonly" in lower
            ) and "-sources" not in lower:
                key = str(jar.resolve())
                if key not in seen:
                    found.append(jar)
                    seen.add(key)

    # Prefer clientonly / client jars first, then merged jars
    found.sort(key=lambda p: (0 if "client" in p.name.lower() else 1, len(str(p))))
    return found


def get_set_accent(recipe_id: str) -> Tuple[Tuple[int, int, int, int], Optional[Tuple[int, int, int, int]]]:
    """Return (primary_border, optional_secondary_inner_border) based on the elemental set."""
    if recipe_id.startswith("wind_ronin") or recipe_id in ("gale_core", "typhoon_whisper"):
        return ACCENT_WIND, None
    if recipe_id.startswith("storm_jarl") or recipe_id in ("storm_core", "thunderfang_axe"):
        return ACCENT_STORM_BLUE, ACCENT_STORM_GOLD
    if recipe_id.startswith("ember_ranger") or recipe_id in ("ember_core", "ember_recurve_bow"):
        return ACCENT_EMBER, None
    return ACCENT_DEFAULT, None


def get_subtitle(recipe_type: str) -> str:
    if "smithing" in recipe_type:
        return "Mesa de Herrería  •  Elemental Regalia"
    return "Mesa de Crafteo  •  Elemental Regalia"


class TextureLoader:
    """Loads mod item textures and vanilla Minecraft textures with NEAREST scaling."""

    def __init__(self, mc_jars: List[Path]) -> None:
        self.mc_jars = mc_jars
        self._zips: List[zipfile.ZipFile] = []
        for jar in mc_jars:
            try:
                self._zips.append(zipfile.ZipFile(jar, "r"))
            except (OSError, zipfile.BadZipFile):
                continue
        self._cache: Dict[str, Image.Image] = {}
        self.fallback_items: List[str] = []

    def close(self) -> None:
        for zf in self._zips:
            try:
                zf.close()
            except OSError:
                pass
        self._zips.clear()

    @staticmethod
    def _first_frame(img: Image.Image) -> Image.Image:
        """If a texture is a vertical animation strip (e.g. 16x48), crop only the top square frame."""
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

    @staticmethod
    def _render_lightning_rod_icon(raw: Image.Image) -> Image.Image:
        """
        Minecraft's lightning_rod.png is a UV atlas (16x16) with the rod tip & shaft.
        Compose a clean upright 16x16 copper lightning rod sprite from its actual pixels.
        """
        canvas = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        # Top cap (4x4 bulb at (0,0)-(4,4) in vanilla UV)
        bulb = raw.crop((0, 0, 4, 4))
        # Vertical shaft (2x12 at (0,4)-(2,16) in vanilla UV)
        shaft = raw.crop((0, 4, 2, 16))
        canvas.paste(shaft, (7, 4), shaft)
        canvas.paste(bulb, (6, 1), bulb)
        return canvas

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
            candidates = list(VANILLA_TEXTURE_ALIASES.get(name, []))
            candidates.extend([
                f"assets/minecraft/textures/item/{name}.png",
                f"assets/minecraft/textures/block/{name}.png",
            ])
            for zf in self._zips:
                for entry in candidates:
                    try:
                        data = zf.read(entry)
                        img = self._first_frame(Image.open(io.BytesIO(data)))
                        if name == "lightning_rod" and entry.endswith("block/lightning_rod.png"):
                            img = self._render_lightning_rod_icon(img)
                        raw = img
                        break
                    except KeyError:
                        continue
                if raw is not None:
                    break

        if raw is None:
            print(f"[WARN] Texture not found for '{item_id}', using fallback icon.")
            if item_id not in self.fallback_items:
                self.fallback_items.append(item_id)
            scaled = self._make_fallback_icon(item_id)
            if scaled.size != (target_size, target_size):
                scaled = scaled.resize((target_size, target_size), Image.NEAREST)
        else:
            w, h = raw.size
            scale = min(target_size / w, target_size / h)
            new_w = max(1, int(round(w * scale)))
            new_h = max(1, int(round(h * scale)))
            resized = raw.resize((new_w, new_h), Image.NEAREST)
            scaled = Image.new("RGBA", (target_size, target_size), (0, 0, 0, 0))
            scaled.paste(resized, ((target_size - new_w) // 2, (target_size - new_h) // 2), resized)

        self._cache[cache_key] = scaled
        return scaled


def draw_beveled_slot(
    draw: ImageDraw.ImageDraw,
    box: Tuple[int, int, int, int],
    fill: Tuple[int, int, int, int],
    border: int = 2,
) -> None:
    x0, y0, x1, y1 = box
    draw.rectangle([x0, y0, x1, y1], fill=fill)
    for i in range(border):
        draw.line([(x0 + i, y0 + i), (x1 - i, y0 + i)], fill=SLOT_BEVEL_DARK)
        draw.line([(x0 + i, y0 + i), (x0 + i, y1 - i)], fill=SLOT_BEVEL_DARK)
        draw.line([(x0 + i, y1 - i), (x1 - i, y1 - i)], fill=SLOT_BEVEL_LIGHT)
        draw.line([(x1 - i, y0 + i), (x1 - i, y1 - i)], fill=SLOT_BEVEL_LIGHT)


def draw_arrow(draw: ImageDraw.ImageDraw, cx: int, cy: int) -> None:
    """Draw a clean white right-pointing crafting arrow centered at (cx, cy)."""
    shaft = [cx - 22, cy - 5, cx + 2, cy + 5]
    head = [(cx + 2, cy - 15), (cx + 22, cy), (cx + 2, cy + 15)]

    draw.rectangle([shaft[0] + 2, shaft[1] + 2, shaft[2] + 2, shaft[3] + 2], fill=ARROW_SHADOW)
    draw.polygon([(x + 2, y + 2) for x, y in head], fill=ARROW_SHADOW)

    draw.rectangle(shaft, fill=ARROW_COLOR)
    draw.polygon(head, fill=ARROW_COLOR)


def render_recipe_card(
    recipe_id: str,
    recipe_data: dict,
    title: str,
    loader: TextureLoader,
) -> Image.Image:
    """Render a single Minecraft-UI crafting recipe card."""
    width = 480
    height = 300
    img = Image.new("RGBA", (width, height), PANEL_BG)
    draw = ImageDraw.Draw(img)

    # Subtle outer border (#647082)
    draw.rectangle([0, 0, width - 1, height - 1], outline=OUTER_BORDER, width=2)

    # Header: bold white Spanish title + subtitle + thin horizontal divider
    title_font = load_font(20, bold=True)
    sub_font = load_font(12, bold=False)

    # Shrink title slightly if very long
    if draw.textbbox((0, 0), title, font=title_font)[2] > width - 48:
        title_font = load_font(17, bold=True)

    recipe_type = str(recipe_data.get("type", "minecraft:crafting_shaped"))
    subtitle = get_subtitle(recipe_type)

    draw.text((24, 16), title, fill=TITLE_COLOR, font=title_font)
    draw.text((24, 42), subtitle, fill=SUBTITLE_COLOR, font=sub_font)
    draw.line([(24, 64), (width - 24, 64)], fill=DIVIDER_COLOR, width=1)

    # 3x3 crafting grid
    slot_size = 62
    slot_gap = 6
    grid_x = 30
    grid_y = 82

    pattern: List[str] = recipe_data.get("pattern", [])
    key: Dict[str, object] = recipe_data.get("key", {})
    rows = [row.ljust(3)[:3] for row in (pattern + ["   ", "   ", "   "])[:3]]

    for r in range(3):
        for c in range(3):
            sx = grid_x + c * (slot_size + slot_gap)
            sy = grid_y + r * (slot_size + slot_gap)
            draw_beveled_slot(draw, (sx, sy, sx + slot_size - 1, sy + slot_size - 1), SLOT_BG, border=2)

            symbol = rows[r][c]
            if symbol != " " and symbol in key:
                ingredient = key[symbol]
                if isinstance(ingredient, dict):
                    item_id = str(ingredient.get("item") or ingredient.get("id") or "")
                elif isinstance(ingredient, list) and ingredient:
                    first = ingredient[0]
                    item_id = str(first.get("item") or first.get("id") or "") if isinstance(first, dict) else str(first)
                else:
                    item_id = str(ingredient)
                if item_id:
                    icon = loader.get_texture(item_id, target_size=48)
                    ix = sx + (slot_size - 48) // 2
                    iy = sy + (slot_size - 48) // 2
                    img.paste(icon, (ix, iy), icon)

    # Clean white arrow
    grid_right = grid_x + 3 * slot_size + 2 * slot_gap
    grid_center_y = grid_y + (3 * slot_size + 2 * slot_gap) // 2
    arrow_cx = grid_right + 50
    draw_arrow(draw, arrow_cx, grid_center_y)

    # Result slot with elemental set accent border
    result_size = 86
    rx = arrow_cx + 44
    ry = grid_center_y - result_size // 2

    primary_accent, secondary_accent = get_set_accent(recipe_id)

    # Draw highlighted outer elemental border
    draw.rectangle(
        [rx - 4, ry - 4, rx + result_size + 3, ry + result_size + 3],
        outline=primary_accent,
        width=2,
    )
    if secondary_accent is not None:
        # Dual electric-blue + gold accent for Set 2 (Storm Jarl)
        draw.rectangle(
            [rx - 2, ry - 2, rx + result_size + 1, ry + result_size + 1],
            outline=secondary_accent,
            width=2,
        )
    else:
        draw.rectangle(
            [rx - 2, ry - 2, rx + result_size + 1, ry + result_size + 1],
            outline=primary_accent,
            width=1,
        )

    draw_beveled_slot(draw, (rx, ry, rx + result_size - 1, ry + result_size - 1), SLOT_BG, border=2)

    result_obj = recipe_data.get("result", {})
    result_id = str(result_obj.get("id", ""))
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
        bbox = draw.textbbox((0, 0), count_str, font=count_font)
        tw, th = bbox[2] - bbox[0], bbox[3] - bbox[1]
        cx = rx + result_size - tw - 6
        cy = ry + result_size - th - 6
        draw.text((cx + 1, cy + 1), count_str, fill=(0, 0, 0, 255), font=count_font)
        draw.text((cx, cy), count_str, fill=(255, 255, 255, 255), font=count_font)

    return img


def load_spanish_names() -> Dict[str, str]:
    with LANG_ES_PATH.open("r", encoding="utf-8") as f:
        return json.load(f)


def resolve_title(recipe_id: str, result_id: str, lang_es: Dict[str, str]) -> str:
    if ":" in result_id:
        ns, item_name = result_id.split(":", 1)
    else:
        ns, item_name = "elemental_regalia", recipe_id
    key = f"item.{ns}.{item_name}"
    if key in lang_es:
        return lang_es[key]
    return recipe_id.replace("_", " ").title()


def main() -> None:
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    lang_es = load_spanish_names()
    mc_jars = find_minecraft_jars()
    print(f"Found {len(mc_jars)} Minecraft 1.21.4 JAR(s):")
    for jar in mc_jars[:4]:
        print(f"  - {jar}")

    recipe_files = sorted(RECIPE_DIR.glob("*.json"))
    if not recipe_files:
        raise FileNotFoundError(f"No recipe JSON files found in {RECIPE_DIR}")

    loader = TextureLoader(mc_jars)
    generated = 0
    try:
        for recipe_path in recipe_files:
            recipe_id = recipe_path.stem
            with recipe_path.open("r", encoding="utf-8") as f:
                recipe_data = json.load(f)

            result_id = str(recipe_data.get("result", {}).get("id", f"elemental_regalia:{recipe_id}"))
            title = resolve_title(recipe_id, result_id, lang_es)

            card = render_recipe_card(recipe_id, recipe_data, title, loader)
            out_path = OUTPUT_DIR / f"{recipe_id}.png"
            card.save(out_path, "PNG")
            generated += 1
            print(f"[OK] {out_path.relative_to(ROOT)} — '{title}' ({out_path.stat().st_size} bytes)")

        print(f"\nSummary: Generated {generated} recipe cards. Fallbacks used: {len(loader.fallback_items)}")
        if loader.fallback_items:
            print("Fallback items:", ", ".join(loader.fallback_items))
    finally:
        loader.close()


if __name__ == "__main__":
    main()
