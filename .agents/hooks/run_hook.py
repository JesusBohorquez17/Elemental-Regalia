#!/usr/bin/env python3
"""
Antigravity PostToolUse hook adapter for Elemental Regalia.
Reads hook payload JSON from stdin, runs the requested validation script
only when relevant files were touched, and emits valid protojson ({}) on stdout.
"""

from __future__ import annotations

import json
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent.parent


def main() -> int:
    if len(sys.argv) < 2:
        print("{}")
        return 0

    mode = sys.argv[1]
    raw = sys.stdin.read().strip()
    try:
        payload = json.loads(raw) if raw else {}
    except json.JSONDecodeError:
        payload = {}

    tool_args = payload.get("toolCall", {}).get("args", {})
    target_path = str(tool_args.get("Path", "")).replace("\\", "/")

    if mode == "check_1214_items":
        if any(k in target_path for k in ("ModItems.java", "assets/elemental_regalia/items/", "assets/elemental_regalia/lang/")):
            subprocess.run(
                [sys.executable, str(ROOT / "scripts" / "check_1214_items.py")],
                cwd=str(ROOT),
                stdout=sys.stderr,
                stderr=sys.stderr,
                check=False,
            )
    elif mode == "validate_geckolib_assets":
        if any(k in target_path for k in (".geo.json", ".animation.json", "_glowmask.png")):
            subprocess.run(
                [sys.executable, str(ROOT / "scripts" / "validate_geckolib_assets.py")],
                cwd=str(ROOT),
                stdout=sys.stderr,
                stderr=sys.stderr,
                check=False,
            )
    elif mode == "compile_gate":
        if target_path.endswith(".java") and (ROOT / "gradlew.bat").is_file():
            gradle_cmd = str(ROOT / "gradlew.bat") if sys.platform == "win32" else "./gradlew"
            subprocess.run(
                [gradle_cmd, "compileJava", "--quiet"],
                cwd=str(ROOT),
                stdout=sys.stderr,
                stderr=sys.stderr,
                check=False,
            )

    print("{}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
