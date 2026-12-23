#!/usr/bin/env python3
"""
Generate the smartwatch textures and item models (2D icon, 3D model and slot icon).

One item covers all 16 colors. Every dyeable texel belongs to one of four case shades
(edge, shadow, base, light) and is written to its own white mask, so the item color handler can
tint each shade with the matching color of the smartphone palette (see `SmartwatchPalette.kt`):

    tint index 1 = edge    'a'
    tint index 2 = shadow  'c'
    tint index 3 = base    'd'
    tint index 4 = light   'e'

Neutral texels (bezel, metal, screen) go to an untinted layer. In the 3D model, the layers of a face
are identical coplanar quads, the same technique vanilla uses for the grass block overlay.

3D model space: the arm runs along X through a hollow 8x8 section centered on (8, 8, 8), the watch
face points to +Z and 12 o'clock is +Y. Two model units are one player-model pixel, so the model is
meant to be worn at half scale.

Usage: python3 scripts/generate_smartwatch_assets.py
"""

from __future__ import annotations

import json
from pathlib import Path

from PIL import Image

BASE_DIR = Path(__file__).resolve().parent.parent
ASSETS = BASE_DIR / "common/src/main/resources/assets/cobblemon_smartphone"
NEOFORGE_ASSETS = BASE_DIR / "neoforge/src/main/resources/assets/cobblemon_smartphone"
MOD_ID = "cobblemon_smartphone"

# Dyeable shades, in tint index order (index 0 is the untinted layer).
SHADES = "acde"

NEUTRALS = {
    # Bezel and rails (same grays as the smartphone frame)
    "K": "1d1b22",
    "N": "2a2730",
    "n": "332f3b",
    "m": "3f384e",
    # Metal
    "g": "5d586b",
    "G": "8a8599",
    "W": "d5d2e0",
    # Screen (same cyans as the smartphone icon)
    "0": "2c567d",
    "1": "176e90",
    "2": "208bb3",
    "3": "26dbe8",
    "4": "3efee7",
    "5": "aafff3",
    "6": "ffffff",
}

# --------------------------------------------------------------------------------------------------
# 2D icon
# --------------------------------------------------------------------------------------------------

ICON = [
    ".....aaaaaa.....",
    ".....adeeda.....",
    ".....acddca.....",
    "....aaaaaaaa....",
    "...aeeeeeeeda...",
    "...aeKKKKKKda...",
    "...aeK2553KdaGg.",
    "...adK5533KcaWg.",
    "...adK3334KcaGg.",
    "...adK1343Kca...",
    "...adKKKKKKca...",
    "...adccccccca...",
    "....aaaaaaaa....",
    ".....adeeda.....",
    ".....acddca.....",
    ".....aaaaaa.....",
]

SLOT_ICON = [
    ".....xxxxxx.....",
    ".....x....x.....",
    ".....x....x.....",
    "....xxxxxxxx....",
    "...x........x...",
    "...x.oooooo.x...",
    "...x.o....o.xxx.",
    "...x.o....o.x.x.",
    "...x.o....o.xxx.",
    "...x.o....o.x...",
    "...x.oooooo.x...",
    "...x........x...",
    "....xxxxxxxx....",
    ".....x....x.....",
    ".....x....x.....",
    ".....xxxxxx.....",
]

# --------------------------------------------------------------------------------------------------
# 3D model
# --------------------------------------------------------------------------------------------------

TEXTURE_SIZE = 64
TEXELS_PER_UNIT = 2

# Watch face, 12x14 texels (6x7 units), so the case stays inside the 8 units of the wrist. Rows 5-8
# lose the outer column: the colored corners stick out like bumpers over the dark side rails, as in
# the smartphone frame. The cyan texels in the top bezel are the hologram emitter.
FRONT = [
    "..eeeeeeee..",
    ".eddddddddc.",
    "edKKg55gKKdc",
    "edK......Kdc",
    "ddK......Kcc",
    ".mK......Kn.",
    ".nK......KN.",
    ".mK......Kn.",
    ".nK......KN.",
    "edK......Kdc",
    "ddK......Kcc",
    "ddKKKKKKKKca",
    ".dccccccccc.",
    "..aaaaaaaa..",
]

SCREEN = [
    "122221",
    "235632",
    "256332",
    "233342",
    "233432",
    "234332",
    "233352",
    "122221",
]

# One strap link, repeated along the strap.
STRAP_LINK = [
    "ceeeeeec",
    "cddNNddc",
    "cddddddc",
    "acccccca",
]

CLASP = [
    "gGGGGGGGGg",
    "GmmWWWWmmg",
    "GmWmGGmWmg",
    "GmWmGGmWmg",
    "GmmWWWWmmg",
    "gggggggggg",
]


def fill(char: str, width: int, height: int) -> list[str]:
    return [char * width for _ in range(height)]


def tile(pattern: list[str], height: int, offset: int = 0) -> list[str]:
    return [pattern[(row + offset) % len(pattern)] for row in range(height)]


def transpose(art: list[str]) -> list[str]:
    return ["".join(column) for column in zip(*art)]


def depth_rows(chars: str, width: int, height: int) -> list[str]:
    """Rows shaded front to back; the last char repeats."""
    return [chars[min(row, len(chars) - 1)] * width for row in range(height)]


class ModelBuilder:
    """Collects boxes with per-face pixel art, then packs the art into one texture on [finish]."""

    def __init__(self) -> None:
        self.elements: list[dict] = []
        self.pending: list[tuple[dict, list[list[str]]]] = []
        self.pixels = [[""] * TEXTURE_SIZE for _ in range(TEXTURE_SIZE)]
        self.used_rows = 0

    def box(self, name: str, start: tuple, end: tuple, faces: dict[str, list[str]]) -> None:
        sizes = [round((b - a) * TEXELS_PER_UNIT) for a, b in zip(start, end)]
        expected = {
            "north": (sizes[0], sizes[1]), "south": (sizes[0], sizes[1]),
            "east": (sizes[2], sizes[1]), "west": (sizes[2], sizes[1]),
            "up": (sizes[0], sizes[2]), "down": (sizes[0], sizes[2]),
        }
        layers: dict[int, dict] = {}
        for face, art in faces.items():
            size = (len(art[0]), len(art))
            if size != expected[face] or any(len(row) != size[0] for row in art):
                raise ValueError(f"{name}.{face}: art is {size}, expected {expected[face]}")
            for tint in range(len(SHADES) + 1):
                if tint == 0:
                    pixels = [[NEUTRALS.get(char, "") for char in row] for row in art]
                else:
                    pixels = [["ffffff" if char == SHADES[tint - 1] else "" for char in row] for row in art]
                if not any(color for row in pixels for color in row):
                    continue
                quad: dict = {"uv": None, "texture": "#0"}
                if tint:
                    quad["tintindex"] = tint
                self.pending.append((quad, self._collapse(pixels)))
                layers.setdefault(tint, {})[face] = quad
        for tint in sorted(layers):
            self.elements.append({"name": name, "from": list(start), "to": list(end), "faces": layers[tint]})

    @staticmethod
    def _collapse(rows: list[list[str]]) -> list[list[str]]:
        """Stretching one texel over a flat run looks the same, so uniform rows and columns collapse."""
        if all(row == rows[0] for row in rows):
            rows = rows[:1]
        if all(len(set(row)) == 1 for row in rows):
            rows = [row[:1] for row in rows]
        return rows

    def _find(self, art: list[list[str]]) -> tuple[int, int] | None:
        """Position of an identical region already in the texture, so faces can share texels."""
        width, height = len(art[0]), len(art)
        for y in range(self.used_rows - height + 1):
            for x in range(TEXTURE_SIZE - width + 1):
                if all(self.pixels[y + row][x:x + width] == art[row] for row in range(height)):
                    return x, y
        return None

    def finish(self) -> Image.Image:
        """Pack the art, tallest first, fill in every quad's UV and return the texture."""
        shelf_x = shelf_y = shelf_height = 0
        for quad, art in sorted(self.pending, key=lambda item: (-len(item[1]), -len(item[1][0]))):
            width, height = len(art[0]), len(art)
            position = self._find(art)
            if position is None:
                if shelf_x + width > TEXTURE_SIZE:
                    shelf_y += shelf_height
                    shelf_x = shelf_height = 0
                if shelf_y + height > TEXTURE_SIZE:
                    raise RuntimeError("Smartwatch texture is full")
                position = shelf_x, shelf_y
                for row in range(height):
                    self.pixels[shelf_y + row][shelf_x:shelf_x + width] = art[row]
                shelf_x += width
                shelf_height = max(shelf_height, height)
                self.used_rows = max(self.used_rows, shelf_y + height)
            x, y = position
            quad["uv"] = [value * 16 / TEXTURE_SIZE for value in (x, y, x + width, y + height)]

        texture = Image.new("RGBA", (TEXTURE_SIZE, TEXTURE_SIZE), (0, 0, 0, 0))
        for y, row in enumerate(self.pixels):
            for x, color in enumerate(row):
                if color:
                    texture.putpixel((x, y), (*bytes.fromhex(color), 255))
        return texture


def crop(art: list[str], x: int, y: int, width: int, height: int) -> list[str]:
    return [row[x:x + width] for row in art[y:y + height]]


def build_case(model: ModelBuilder) -> None:
    left, top = 5, 11.5  # Model position of the top-left texel of FRONT
    back, front = 12.75, 13.75

    def shell(name: str, x: int, y: int, width: int, height: int, sides: str, inner: str = "", rail: bool = False) -> None:
        depth = round((front - back) * TEXELS_PER_UNIT)
        x0, y1 = left + x / 2, top - y / 2
        faces = {"south": crop(FRONT, x, y, width, height), "north": fill("K", width, height)}
        palette = {"up": "edd", "down": "cca", "west": "ddc", "east": "dcc"}
        if rail:
            palette = {"west": "mnN", "east": "nNN"}
        for side in sides.split():
            chars = palette[side]
            if side == "up":  # Texture top is the back (z min)
                faces[side] = depth_rows(chars[::-1], width, depth)
            elif side == "down":  # Texture top is the front (z max)
                faces[side] = depth_rows(chars, width, depth)
            elif side == "east":  # Texture left is the front (z max)
                faces[side] = transpose(depth_rows(chars, height, depth))
            else:  # Texture left is the back (z min)
                faces[side] = transpose(depth_rows(chars[::-1], height, depth))
        for side in inner.split():  # Walls of the recess around the screen
            faces[side] = fill("K", width, depth) if side in ("up", "down") else fill("K", depth, height)
        model.box(name, (x0, y1 - height / 2, back), (x0 + width / 2, y1, front), faces)

    shell("top_edge", 2, 0, 8, 1, "up west east")
    shell("top_step", 1, 1, 10, 1, "up west east")
    shell("top_bezel", 0, 2, 12, 1, "up west east", inner="down")
    shell("bumper_top_left", 0, 3, 3, 2, "west down", inner="east")
    shell("rail_left", 1, 5, 2, 4, "west", inner="east", rail=True)
    shell("bumper_bottom_left", 0, 9, 3, 2, "up west", inner="east")
    shell("bumper_top_right", 9, 3, 3, 2, "east down", inner="west")
    shell("rail_right", 9, 5, 2, 4, "east", inner="west", rail=True)
    shell("bumper_bottom_right", 9, 9, 3, 2, "up east", inner="west")
    shell("bottom_bezel", 0, 11, 12, 1, "west east down", inner="up")
    shell("bottom_step", 1, 12, 10, 1, "west east down")
    shell("bottom_edge", 2, 13, 8, 1, "west east down")

    model.box("screen", (6.5, 6, 12.75), (9.5, 10, 13.25), {"south": SCREEN})

    # Crown, sitting on the right rail.
    model.box("crown", (10.5, 7.5, 13), (11, 8.5, 13.5), {
        "south": ["W", "G"], "north": fill("g", 1, 2), "east": ["G", "g"], "up": ["W"], "down": ["g"],
    })


def build_strap(model: ModelBuilder) -> None:
    edge = "dc"
    # The strap wraps the arm: 8x8 hollow, 0.75 thick so it clears the outer skin layer (0.5).
    model.box("strap_top", (6, 12, 3.25), (10, 12.75, 12.75), {
        "up": tile(STRAP_LINK, 19), "down": fill("K", 8, 19),
        "west": depth_rows(edge, 19, 2), "east": depth_rows(edge, 19, 2),
        "north": tile(STRAP_LINK, 2), "south": tile(STRAP_LINK, 2),
    })
    model.box("strap_bottom", (6, 3.25, 3.25), (10, 4, 12.75), {
        "down": tile(STRAP_LINK, 19), "up": fill("K", 8, 19),
        "west": depth_rows(edge, 19, 2), "east": depth_rows(edge, 19, 2),
        "north": tile(STRAP_LINK, 2), "south": tile(STRAP_LINK, 2),
    })
    model.box("strap_back", (6, 4, 3.25), (10, 12, 4), {
        "north": tile(STRAP_LINK, 16, 2), "south": fill("K", 8, 16),
        "west": fill("c", 2, 16), "east": fill("c", 2, 16),
    })
    model.box("strap_front", (6, 4, 12), (10, 12, 12.75), {
        "south": tile(STRAP_LINK, 16, 2), "north": fill("K", 8, 16),
        "west": fill("c", 2, 16), "east": fill("c", 2, 16),
    })
    # Lugs: metal hinges joining the strap to the case.
    for name, y0 in (("lug_top", 11.5), ("lug_bottom", 4)):
        model.box(name, (6.5, y0, 12.75), (9.5, y0 + 0.5, 13.25), {
            "south": ["gGGGGg"], "up": ["gGGGGg"], "down": fill("n", 6, 1), "west": ["g"], "east": ["g"],
        })
    model.box("clasp", (5.5, 6.5, 2.75), (10.5, 9.5, 3.75), {
        "north": CLASP, "up": fill("G", 10, 2), "down": fill("g", 10, 2),
        "west": fill("g", 2, 6), "east": fill("g", 2, 6),
    })


# In the hand, the watch keeps its real proportion to the smartphone. The worn pose is applied in code.
FIRST_PERSON = {"rotation": [14, -32, 6], "translation": [-1.25, 4.9, 0.5], "scale": [0.34, 0.34, 0.34]}
THIRD_PERSON = {"rotation": [-75, 0, 180], "translation": [0, 1.75, 1], "scale": [0.45, 0.45, 0.45]}
DISPLAY = {
    "thirdperson_righthand": THIRD_PERSON,
    "thirdperson_lefthand": THIRD_PERSON,
    "firstperson_righthand": FIRST_PERSON,
    "firstperson_lefthand": FIRST_PERSON,
    "ground": {"translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "gui": {"rotation": [22, 28, 0], "scale": [0.95, 0.95, 0.95]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, -4]},
}


def write_json(path: Path, data: dict) -> None:
    text = json.dumps(data, indent=2)
    path.write_text(compact_arrays(text) + "\n")


def compact_arrays(text: str) -> str:
    """Keep numeric arrays on one line, as Blockbench does."""
    import re

    return re.sub(
        r"\[\s*((?:-?[\d.]+,?\s*)+)\]",
        lambda match: "[" + ", ".join(match.group(1).replace(",", " ").split()) + "]",
        text,
    )


def icon_layers() -> list[Image.Image]:
    layers = [Image.new("RGBA", (16, 16), (0, 0, 0, 0)) for _ in range(len(SHADES) + 1)]
    for y, row in enumerate(ICON):
        if len(row) != 16:
            raise ValueError(f"ICON row {y} has {len(row)} columns")
        for x, char in enumerate(row):
            if char in SHADES:
                layers[SHADES.index(char) + 1].putpixel((x, y), (255, 255, 255, 255))
            elif char != ".":
                layers[0].putpixel((x, y), (*bytes.fromhex(NEUTRALS[char]), 255))
    return layers


def slot_icon() -> Image.Image:
    # Same grays as slot_smartphone.png
    colors = {"x": (43, 43, 43, 255), "o": (74, 74, 74, 255)}
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(SLOT_ICON):
        for x, char in enumerate(row):
            if char in colors:
                image.putpixel((x, y), colors[char])
    return image


def main() -> None:
    item_textures = ASSETS / "textures/item"
    item_models = ASSETS / "models/item"

    names = ["smartwatch"] + [f"smartwatch_shade{i + 1}" for i in range(len(SHADES))]
    for name, image in zip(names, icon_layers()):
        image.save(item_textures / f"{name}.png")
    write_json(item_models / "smartwatch.json", {
        "parent": "minecraft:item/generated",
        "textures": {f"layer{i}": f"{MOD_ID}:item/{name}" for i, name in enumerate(names)},
    })

    model = ModelBuilder()
    build_strap(model)
    build_case(model)
    model.finish().save(item_textures / "smartwatch_3d.png")
    write_json(item_models / "smartwatch_3d.json", {
        "texture_size": [TEXTURE_SIZE, TEXTURE_SIZE],
        "textures": {"0": f"{MOD_ID}:item/smartwatch_3d", "particle": f"{MOD_ID}:item/smartwatch_3d"},
        "elements": model.elements,
        "display": DISPLAY,
    })

    # Accessories, Trinkets and Curios each read the slot icon from a different folder.
    icon = slot_icon()
    for path in (
        ASSETS / "textures/gui/slot/slot_smartwatch.png",
        ASSETS / "textures/item/slot_smartwatch.png",
        NEOFORGE_ASSETS / "textures/slot/slot_smartwatch.png",
    ):
        icon.save(path)

    quads = sum(len(element["faces"]) for element in model.elements)
    print(f"Smartwatch: {len(model.elements)} elements, {quads} quads, texture rows used: {model.used_rows}/{TEXTURE_SIZE}")


if __name__ == "__main__":
    main()
