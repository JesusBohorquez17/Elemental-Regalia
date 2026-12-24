#!/usr/bin/env python3
"""
Generates AAA pixel-art 3D textures + emissive glowmasks for Typhoon Whisper:
  - assets/elemental_regalia/textures/item/typhoon_whisper.png (64x64)
  - assets/elemental_regalia/textures/item/typhoon_whisper_glowmask.png (64x64)

Visual spec (matched to docs/references/ Wind Ronin sheet):
  - Clean tempered steel blade with smooth hue-shifted metallic gradient:
      dark indigo-slate spine (mune) -> cool blue-steel fuller -> bright polished
      silver central bevel (ji) -> continuous luminous cyan cutting edge (ha).
  - ZERO random cyan spots or runes on the blade flats, spine, or handle.
  - Crisp sky-blue diamond tsuka-ito handle wrap over dark navy rayskin + subtle gold menuki.
  - Richly shaded burnished gold fittings (octagonal wind-swirl tsuba, habaki, fuchi, kashira).
  - Glowmask illuminates ONLY the continuous cyan cutting edge and a minimal inner accent on tsuba.
"""

from __future__ import annotations

from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ITEM_TEX_DIR = ROOT / "src" / "main" / "resources" / "assets" / "elemental_regalia" / "textures" / "item"


def lerp_rgba(
    c0: tuple[int, int, int, int],
    c1: tuple[int, int, int, int],
    t: float,
) -> tuple[int, int, int, int]:
    t = max(0.0, min(1.0, t))
    return (
        int(round(c0[0] + (c1[0] - c0[0]) * t)),
        int(round(c0[1] + (c1[1] - c0[1]) * t)),
        int(round(c0[2] + (c1[2] - c0[2]) * t)),
        int(round(c0[3] + (c1[3] - c0[3]) * t)),
    )


def generate_typhoon_whisper_textures() -> None:
    ITEM_TEX_DIR.mkdir(parents=True, exist_ok=True)
    base = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    glow = Image.new("RGBA", (64, 64), (0, 0, 0, 0))

    bp = base.load()
    gp = glow.load()

    # -------------------------------------------------------------------------
    # Palette (Hue-shifted AAA pixel-art matched to Wind Ronin reference sheet)
    # -------------------------------------------------------------------------
    # Tsuka (dark navy rayskin + sky-blue silk tsuka-ito cord)
    SAME_SHADOW = (11, 17, 30, 255)
    SAME_NAVY = (18, 28, 48, 255)
    ITO_SHADOW = (30, 88, 132, 255)
    ITO_MID = (52, 138, 188, 255)
    ITO_SKY = (92, 190, 232, 255)
    ITO_SPEC = (154, 230, 255, 255)

    # Gold fittings (warm umbra bronze -> antique gold -> burnished ivory-gold)
    GOLD_UMBRA = (92, 58, 14, 255)
    GOLD_SHADOW = (132, 88, 20, 255)
    GOLD_DARK = (174, 122, 32, 255)
    GOLD_MID = (216, 164, 52, 255)
    GOLD_BRIGHT = (244, 204, 88, 255)
    GOLD_SPEC = (255, 238, 164, 255)

    # Tempered steel blade (cool indigo-blue spine -> warm-silver central bevel)
    SPINE_BASE = (48, 62, 82, 255)
    SPINE_TIP = (58, 74, 96, 255)

    FULLER_BASE = (68, 86, 110, 255)
    FULLER_TIP = (82, 102, 128, 255)

    BLUE_STEEL_BASE = (96, 118, 142, 255)
    BLUE_STEEL_TIP = (114, 138, 162, 255)

    MID_STEEL_BASE = (134, 156, 178, 255)
    MID_STEEL_TIP = (154, 178, 198, 255)

    SILVER_MID_BASE = (172, 192, 210, 255)
    SILVER_MID_TIP = (194, 214, 230, 255)

    SILVER_SPEC_BASE = (202, 220, 234, 255)
    SILVER_SPEC_TIP = (228, 242, 250, 255)

    YAKIBA_ICE_BASE = (178, 230, 246, 255)
    YAKIBA_ICE_TIP = (214, 248, 255, 255)

    # Continuous wind-infused cyan cutting edge (ha)
    EDGE_CYAN_BASE = (84, 230, 255, 255)
    EDGE_CYAN_TIP = (192, 253, 255, 255)
    GLOW_CYAN_BASE = (88, 234, 255, 255)
    GLOW_CYAN_TIP = (178, 252, 255, 255)

    # -------------------------------------------------------------------------
    # 1. CURVED TEMPERED STEEL BLADE (v=14..58 -> 44px vertical resolution)
    #    - West flat face (-X): u=0..8  (u=0 is -Z cutting edge, u=7 is +Z spine)
    #    - East flat face (+X): u=16..24 (mirrored: u=23 is -Z cutting edge, u=16 is +Z spine)
    #    - North cutting edge (-Z): u=8..10 (glowing cyan razor edge!)
    #    - South spine (+Z) & internal faces: u=12..14 (dark blue-steel, ZERO glow!)
    # -------------------------------------------------------------------------
    v_top, v_bot = 14, 57
    span = float(v_bot - v_top)

    for v in range(v_top, v_bot + 1):
        # t = 0.0 at blade base (near habaki), t = 1.0 at kissaki apex
        t = (v_bot - v) / span
        # Subtle upper-blade metallic sheen curve
        sheen = t ** 0.85

        row_colors = [
            lerp_rgba(EDGE_CYAN_BASE, EDGE_CYAN_TIP, t),       # dx=0: Cutting edge (ha) - cyan
            lerp_rgba(YAKIBA_ICE_BASE, YAKIBA_ICE_TIP, sheen), # dx=1: Crisp icy-silver bevel transition
            lerp_rgba(SILVER_SPEC_BASE, SILVER_SPEC_TIP, sheen), # dx=2: Bright silver shinogi highlight
            lerp_rgba(SILVER_MID_BASE, SILVER_MID_TIP, sheen),   # dx=3: Polished central silver plane (ji)
            lerp_rgba(MID_STEEL_BASE, MID_STEEL_TIP, sheen),     # dx=4: Mid cool steel
            lerp_rgba(BLUE_STEEL_BASE, BLUE_STEEL_TIP, sheen),   # dx=5: Tempered blue-steel
            lerp_rgba(FULLER_BASE, FULLER_TIP, sheen),           # dx=6: Deep slate-blue groove (bo-hi)
            lerp_rgba(SPINE_BASE, SPINE_TIP, sheen),             # dx=7: Dark blue-steel spine (mune)
        ]

        for dx, col in enumerate(row_colors):
            bp[dx, v] = col           # West face (u=0..7)
            bp[23 - dx, v] = col      # East face mirrored (u=16..23)

        # ONLY dx=0 (the razor cutting edge column) glows in _glowmask.png!
        edge_glow = lerp_rgba(GLOW_CYAN_BASE, GLOW_CYAN_TIP, t)
        gp[0, v] = edge_glow
        gp[23, v] = edge_glow

        # North face (-Z front razor edge): u=8..10
        bp[8, v] = row_colors[0]
        bp[9, v] = row_colors[0]
        gp[8, v] = edge_glow
        gp[9, v] = edge_glow

        # South face (+Z back spine & internal caps): u=12..14 (strictly non-glowing)
        bp[12, v] = row_colors[7]
        bp[13, v] = row_colors[6]

    # -------------------------------------------------------------------------
    # 2. TSUKA HANDLE WRAP (Crisp sky-blue tsuka-ito diamonds over dark navy)
    #    - East/West wide faces (6x16): u=28..34, v=16..32
    #    - North/South narrow edges (4x16): u=34..38, v=16..32
    #    - Caps (4x4): u=28..32, v=32..36
    # -------------------------------------------------------------------------
    # 4 diamond cycles of 4 rows each = 16 rows
    diamond_rows = [
        # Row 0: X-crossing knot of sky-blue silk cord
        [ITO_SHADOW, ITO_MID, ITO_SPEC, ITO_SKY, ITO_MID, ITO_SHADOW],
        # Row 1: Upper diamond opening showing dark navy rayskin
        [ITO_MID, ITO_SPEC, SAME_SHADOW, SAME_NAVY, ITO_SKY, ITO_SHADOW],
        # Row 2: Lower diamond opening showing dark navy rayskin
        [ITO_MID, ITO_SKY, SAME_NAVY, SAME_SHADOW, ITO_MID, ITO_SHADOW],
        # Row 3: Converging cord wrap with subtle shadow
        [ITO_SHADOW, ITO_MID, ITO_SKY, ITO_SPEC, ITO_MID, ITO_SHADOW],
    ]
    for ry in range(16):
        pat = diamond_rows[ry % 4]
        for rx in range(6):
            bp[28 + rx, 16 + ry] = pat[rx]

    # Subtle golden menuki ornament tucked inside the middle diamond (rows 5..6 & 9..10)
    bp[30, 21] = GOLD_BRIGHT
    bp[31, 21] = GOLD_MID
    bp[30, 22] = GOLD_MID
    bp[31, 22] = GOLD_DARK

    # Narrow front/back edges of wrapped handle (crisp alternating crossovers)
    for ry in range(16):
        phase = ry % 4
        if phase in (0, 3):
            edge_pat = [ITO_SHADOW, ITO_SKY, ITO_SPEC, ITO_MID]
        else:
            edge_pat = [ITO_SHADOW, ITO_MID, ITO_SKY, ITO_SHADOW]
        for rx in range(4):
            bp[34 + rx, 16 + ry] = edge_pat[rx]

    for v in range(32, 36):
        for u in range(28, 34):
            bp[u, v] = SAME_SHADOW

    # -------------------------------------------------------------------------
    # 3. GOLDEN TSUBA (Octagonal wind-swirl guard)
    #    - Glowing diametric strip (4x12 at u=40..44, v=0..12): has 2 minimal
    #      1px cyan inlays inside the inner bronze groove (v=2 and v=9)
    #    - Non-glowing diametric strip (4x12 at u=44..48, v=0..12): pure gold/bronze
    #    - Outer octagonal rim strip (12x3 at u=40..52, v=13..16): burnished gold
    # -------------------------------------------------------------------------
    # Radial profile across 12 texels (v=0..11 from -R rim to +R rim)
    tsuba_radial = [
        [GOLD_DARK,   GOLD_SPEC,   GOLD_BRIGHT, GOLD_MID],    # v=0: Outer raised octagonal rim
        [GOLD_MID,    GOLD_BRIGHT, GOLD_MID,    GOLD_DARK],   # v=1: Inner rim bevel
        [GOLD_UMBRA,  GOLD_SHADOW, GOLD_UMBRA,  GOLD_SHADOW], # v=2: Recessed wind groove
        [GOLD_SHADOW, GOLD_MID,    GOLD_BRIGHT, GOLD_DARK],   # v=3: Inner swirl ridge
        [GOLD_DARK,   GOLD_BRIGHT, GOLD_SPEC,   GOLD_MID],    # v=4: Central seppa seat
        [GOLD_MID,    GOLD_BRIGHT, GOLD_BRIGHT, GOLD_MID],    # v=5: Center
        [GOLD_MID,    GOLD_BRIGHT, GOLD_BRIGHT, GOLD_MID],    # v=6: Center
        [GOLD_MID,    GOLD_SPEC,   GOLD_BRIGHT, GOLD_DARK],   # v=7: Central seppa seat
        [GOLD_DARK,   GOLD_BRIGHT, GOLD_MID,    GOLD_SHADOW], # v=8: Inner swirl ridge
        [GOLD_SHADOW, GOLD_UMBRA,  GOLD_SHADOW, GOLD_UMBRA],  # v=9: Recessed wind groove
        [GOLD_DARK,   GOLD_MID,    GOLD_BRIGHT, GOLD_MID],    # v=10: Inner rim bevel
        [GOLD_MID,    GOLD_BRIGHT, GOLD_SPEC,   GOLD_DARK],   # v=11: Outer raised octagonal rim
    ]
    for dv, row in enumerate(tsuba_radial):
        for du, col in enumerate(row):
            bp[40 + du, dv] = col
            bp[44 + du, dv] = col

    # Minimal cyan wind-inlay accent on the primary recessed groove (v=2 & v=9, u=41..42)
    TSUBA_CYAN = (84, 232, 255, 255)
    TSUBA_GLOW = (96, 238, 255, 235)
    for u_in in (41, 42):
        bp[u_in, 2] = TSUBA_CYAN
        bp[u_in, 9] = TSUBA_CYAN
        gp[u_in, 2] = TSUBA_GLOW
        gp[u_in, 9] = TSUBA_GLOW

    # Tsuba outer octagonal side rim (u=40..52, v=13..16) - burnished gold with top highlight & bottom shadow
    for u in range(40, 52):
        bp[u, 13] = GOLD_SPEC if (u % 4 in (1, 2)) else GOLD_BRIGHT
        bp[u, 14] = GOLD_MID if (u % 2 == 0) else GOLD_BRIGHT
        bp[u, 15] = GOLD_SHADOW

    # -------------------------------------------------------------------------
    # 4. HABAKI (Golden blade collar: u=40..52, v=18..24, 6x5 side + 4x5 front/back)
    # -------------------------------------------------------------------------
    for dv in range(5):
        for du in range(12):
            if dv == 0:
                col = GOLD_SPEC if du in (1, 2, 7, 8) else GOLD_BRIGHT
            elif dv == 4:
                col = GOLD_UMBRA if du in (0, 5, 6, 11) else GOLD_SHADOW
            else:
                # Subtle diagonal yasurime brushed gold sheen
                s = (du + dv) % 4
                if s == 0:
                    col = GOLD_SPEC
                elif s == 1:
                    col = GOLD_BRIGHT
                elif s == 2:
                    col = GOLD_MID
                else:
                    col = GOLD_DARK
            bp[40 + du, 18 + dv] = col

    # -------------------------------------------------------------------------
    # 5. KASHIRA, FUCHI & SEPPA GOLD FITTINGS (u=40..52, v=26..34)
    #    Strictly pure shaded gold — ZERO cyan pixels or glowmask leaks!
    # -------------------------------------------------------------------------
    for dv in range(8):
        for du in range(12):
            if dv == 0:
                col = GOLD_SPEC if (1 <= (du % 6) <= 3) else GOLD_BRIGHT
            elif dv in (6, 7):
                col = GOLD_UMBRA if dv == 7 else GOLD_SHADOW
            elif du % 6 == 0:
                col = GOLD_BRIGHT
            elif du % 6 == 5:
                col = GOLD_SHADOW
            elif dv == 1:
                col = GOLD_BRIGHT
            else:
                col = GOLD_MID if ((du + dv) % 3 != 0) else GOLD_DARK
            bp[40 + du, 26 + dv] = col

    base_path = ITEM_TEX_DIR / "typhoon_whisper.png"
    glow_path = ITEM_TEX_DIR / "typhoon_whisper_glowmask.png"
    base.save(base_path, "PNG")
    glow.save(glow_path, "PNG")
    print(f"[OK] Generated {base_path.name} ({base.size}) and {glow_path.name} ({glow.size})")


if __name__ == "__main__":
    generate_typhoon_whisper_textures()
