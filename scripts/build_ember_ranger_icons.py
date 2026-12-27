"""Generate crisp 16x16 item icons for Set 3: Ember Ranger (Montaraz de la Brasa)."""
from pathlib import Path
from PIL import Image

OUT_DIR = Path("src/main/resources/assets/elemental_regalia/textures/item")

PALETTE = {
    ".": (0, 0, 0, 0),
    # Dark moss green (hood, half-cape, neckerchief)
    "g": (26, 36, 24, 255),
    "G": (46, 59, 43, 255),
    "h": (68, 86, 59, 255),
    "H": (96, 118, 80, 255),
    # Tanned brown leather (coat, boots, straps, bow wood)
    "b": (42, 24, 12, 255),
    "B": (74, 44, 24, 255),
    "l": (96, 60, 34, 255),
    "L": (128, 80, 44, 255),
    "t": (160, 106, 62, 255),
    # Charcoal cloth / volcanic rock / mask
    "k": (22, 24, 28, 255),
    "K": (44, 48, 52, 255),
    "c": (66, 72, 78, 255),
    "C": (92, 98, 106, 255),
    # Bronze / buckle / bone accent
    "m": (140, 100, 56, 255),
    "M": (196, 152, 92, 255),
    # Incandescent ember / amber glow
    "r": (176, 48, 8, 255),
    "o": (255, 107, 26, 255),
    "a": (255, 184, 48, 255),
    "w": (255, 240, 204, 255),
}

ICONS = {
    # Volcanic cracked rock orb with blazing ember core & floating sparks
    "ember_core": [
        "......o.........",
        "....kKrk....a...",
        "...kCcrok.......",
        "..kKroaoKk..o...",
        ".kCkoawaoKk.....",
        ".kKrawawaoKk....",
        "kKroawawaoCKk...",
        "kCroawawaoKk....",
        ".kKroaoaoCKk....",
        ".kCKroaoCKk..o..",
        "..kKroaoKk......",
        "...kCrorKk......",
        "..o.kKKkk.......",
        ".....kkk...o....",
        "................",
        "................",
    ],
    # Deep dark moss-green pointed hood, dark charcoal mask, tied scarf
    "ember_ranger_helmet": [
        "................",
        "......gggg......",
        ".....gGhHhg.....",
        "....gGhHHhGg....",
        "...gGhHGGhHGg...",
        "...gGhGkkgHGg...",
        "..gGhGkkkkGhGg..",
        "..gGgkKKKKkgGg..",
        "..gGgkKccKkgGg..",
        "...gGgkKKkgGg...",
        "...gGGgkkggGg...",
        "..gGhHGmmGHhGg..",
        ".gGhHGGhHGGhHGg.",
        "..gGGg.gGg.gGg..",
        ".......gGg......",
        "................",
    ],
    # Tanned leather chestplate, moss half-cape on left, ember-fletched quiver on right
    "ember_ranger_chestplate": [
        "...........o.a..",
        "....bBBb..oao...",
        "...bLLlBb.bBl...",
        "..bLtlBggGbLb...",
        ".bLtlBgGhHGgBb..",
        ".bBlBggGhHGGgb..",
        "..bbBlBgGhHGgb..",
        "...bLlBlgGhGgb..",
        "...bLLlBlgGggb..",
        "...bBlLlBlgGgb..",
        "..bLtlMMlBgggb..",
        "..bBlBBBBb.ggb..",
        "..bBbLlLlB..gb..",
        "...bbBBBBb......",
        "................",
        "................",
    ],
    # Dark charcoal/olive tracker leggings, leather belt, knee pads, glowing amber oil flask
    "ember_ranger_leggings": [
        "................",
        "....bbbbbbbb....",
        "...bLLmMMmLLb...",
        "...bBBBBBBBBk...",
        "...kKKkGGkKKb...",
        "..bLKkGGGkKbob..",
        "..bBKkGkGkKwaob.",
        "...kKKk.kKKbob..",
        "...kGGk.kGGk....",
        "...bLLb.bLLb....",
        "...bLBb.bLBb....",
        "...kKKk.kKKk....",
        "...kGGk.kGGk....",
        "...bBBb.bBBb....",
        "...bBBb.bBBb....",
        "................",
    ],
    # Tall tanned leather scout boots with folded cuffs, straps, bronze buckles & thick soles
    "ember_ranger_boots": [
        "................",
        "................",
        "..bbbb...bbbb...",
        ".bLttLb.bLttLb..",
        ".bLLlLb.bLLlLb..",
        "..bBBb...bBBb...",
        "..bLMb...bLMb...",
        "..bLlB...bLlB...",
        "..bLMb...bLMb...",
        "..bLlB...bLlB...",
        ".bLLlB..bLLlB...",
        "bLtLLBb.bLtLLb..",
        "bBBBBBb.bBBBBb..",
        "bbbbbbb.bbbbbb..",
        "................",
        "................",
    ],
    # Diagonal recurve bow: dark carved wood, volcanic ember cracks, glowing taut amber string
    "ember_recurve_bow": [
        "..............b.",
        ".............bLb",
        "...........bbob.",
        ".........bBLoa..",
        "........bLoBa...",
        ".......bLBa.a...",
        "......bKkb.o....",
        ".....bKkb.a.....",
        "....bLkb.o......",
        "...bLoB.a.......",
        "..bLoB.o........",
        "..bLB.a.........",
        ".bLoBa..........",
        ".bLbb...........",
        "bBb.............",
        "................",
    ],
}


def render_icon(name: str, grid: list[str]) -> Path:
    assert len(grid) == 16, f"{name}: expected 16 rows, got {len(grid)}"
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y, row in enumerate(grid):
        assert len(row) == 16, f"{name} row {y}: expected 16 cols, got {len(row)}"
        for x, ch in enumerate(row):
            px[x, y] = PALETTE[ch]
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    out_path = OUT_DIR / f"{name}.png"
    img.save(out_path)
    return out_path


def main() -> None:
    for name, grid in ICONS.items():
        path = render_icon(name, grid)
        print(f"Generated {path}")


if __name__ == "__main__":
    main()
