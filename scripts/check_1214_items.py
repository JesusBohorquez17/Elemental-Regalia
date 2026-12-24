#!/usr/bin/env python3
"""
check_1214_items.py - Validates Minecraft 1.21.4 item requirements for Elemental Regalia.

Checks that every item registered in ModItems.java has:
  1. Mandatory 1.21.4 item descriptor: assets/elemental_regalia/items/<id>.json
  2. Item model JSON: assets/elemental_regalia/models/item/<id>.json
  3. Translations in both lang/es_es.json and lang/en_us.json
"""

from __future__ import annotations

import json
import re
import sys
from pathlib import Path

MOD_ID = "elemental_regalia"
ROOT = Path(__file__).resolve().parent.parent
MOD_ITEMS_JAVA = ROOT / "src" / "main" / "java" / "com" / "elementalregalia" / "registry" / "ModItems.java"
ASSETS_DIR = ROOT / "src" / "main" / "resources" / "assets" / MOD_ID
ITEMS_DIR = ASSETS_DIR / "items"
MODELS_ITEM_DIR = ASSETS_DIR / "models" / "item"
LANG_DIR = ASSETS_DIR / "lang"

# Matches register("item_id", ...) or registerItem("item_id", ...)
REGISTER_PATTERN = re.compile(r'\bregister(?:Item)?\s*\(\s*"([a-z0-9_]+)"')


def load_json(path: Path, errors: list[str]) -> dict | None:
    if not path.is_file():
        errors.append(f"MISSING: {path.relative_to(ROOT)}")
        return None
    try:
        with path.open("r", encoding="utf-8") as fh:
            data = json.load(fh)
        if not isinstance(data, dict):
            errors.append(f"INVALID JSON (expected object): {path.relative_to(ROOT)}")
            return None
        return data
    except json.JSONDecodeError as exc:
        errors.append(f"JSON SYNTAX ERROR in {path.relative_to(ROOT)}: {exc}")
        return None


def main() -> int:
    errors: list[str] = []

    if not MOD_ITEMS_JAVA.is_file():
        print(f"[ERROR] ModItems.java not found at {MOD_ITEMS_JAVA.relative_to(ROOT)}")
        return 1

    java_source = MOD_ITEMS_JAVA.read_text(encoding="utf-8")
    # Strip single-line and block comments before matching
    cleaned = re.sub(r"//.*", "", java_source)
    cleaned = re.sub(r"/\*.*?\*/", "", cleaned, flags=re.DOTALL)
    item_ids = list(dict.fromkeys(REGISTER_PATTERN.findall(cleaned)))

    if not item_ids:
        print(f"[ERROR] No registered items found in {MOD_ITEMS_JAVA.relative_to(ROOT)}")
        return 1

    es_lang = load_json(LANG_DIR / "es_es.json", errors) or {}
    en_lang = load_json(LANG_DIR / "en_us.json", errors) or {}

    for item_id in item_ids:
        # 1. Mandatory 1.21.4 item descriptor
        descriptor_path = ITEMS_DIR / f"{item_id}.json"
        descriptor = load_json(descriptor_path, errors)
        if descriptor is not None:
            model_obj = descriptor.get("model")
            if not isinstance(model_obj, dict) or "type" not in model_obj:
                errors.append(
                    f"INVALID DESCRIPTOR in {descriptor_path.relative_to(ROOT)}: "
                    "missing 'model.type'"
                )

        # 2. Item model JSON
        model_path = MODELS_ITEM_DIR / f"{item_id}.json"
        load_json(model_path, errors)

        # 3. Translations
        lang_key = f"item.{MOD_ID}.{item_id}"
        if lang_key not in es_lang:
            errors.append(f"MISSING TRANSLATION in es_es.json: '{lang_key}'")
        if lang_key not in en_lang:
            errors.append(f"MISSING TRANSLATION in en_us.json: '{lang_key}'")

    if errors:
        print(f"[FAIL] 1.21.4 item validation failed ({len(errors)} issue(s)):")
        for err in errors:
            print(f"  - {err}")
        return 1

    print(
        f"[OK] All {len(item_ids)} items in ModItems.java passed 1.21.4 descriptor, "
        f"model, and translation checks: {', '.join(item_ids)}"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
