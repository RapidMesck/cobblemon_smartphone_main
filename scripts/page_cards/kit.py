"""
Drawing kit of the project page cards.

Everything sits on a 4 px grid, the same size a pixel has on the phone at GUI scale 4, so the captures
and the frames match. Colors, wallpapers, icons and item art are read from the mod resources.
"""

from __future__ import annotations

import json
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
RESOURCES = ROOT / "common/src/main/resources/assets/cobblemon_smartphone"
TEXTURES = RESOURCES / "textures"
CAPTURES = HERE / "captures"

GRID = 4
WIDTH = 1600
TOP_MARGIN = 6 * GRID
CAPTURE_SIZE = (1600, 960)

CREAM = "#f6ecdc"
PLATE = "#26262c"
INK = "#141418"
WHITE = "#ffffff"
BLACK = "#000000"
CLEAR = (0, 0, 0, 0)
SHADOW = (8, 8, 14, 90)

# Size of one font pixel in font units: em size / pixel size
FONT_EM = {10: 1400 / 75, 25: 1230 / 30}

# Where the phone is in a capture: left, top, width, height
APP_AREA = (390, 78, 822, 806)
HOME_AREA = (536, 64, 524, 828)

BELL = [
    "     ##     ",
    "    ####    ",
    "   ######   ",
    "  ########  ",
    "  ########  ",
    "  ########  ",
    "  ########  ",
    " ########## ",
    "############",
    "            ",
    "    ####    ",
    "     ##     ",
]


# --- Colors and files -------------------------------------------------------------------------

def rgba(color: str, alpha: int = 255) -> tuple:
    color = color.lstrip("#")
    return tuple(int(color[i:i + 2], 16) for i in (0, 2, 4)) + (alpha,)


def mix(first: str, second: str, amount: float) -> str:
    a, b = rgba(first), rgba(second)
    return "#%02x%02x%02x" % tuple(round(a[i] + (b[i] - a[i]) * amount) for i in range(3))


def lighter(color: str, amount: float) -> str:
    return mix(theme(color)["primary"], WHITE, amount)


def darker(color: str, amount: float) -> str:
    return mix(theme(color)["primary"], BLACK, amount)


def theme(color: str) -> dict:
    return json.loads((RESOURCES / f"themes/{color}.json").read_text())["colors"]


def load(path: Path) -> Image.Image:
    return Image.open(path).convert("RGBA")


def capture(name: str) -> Image.Image:
    files = [p for p in (CAPTURES / f"{name}{ext}" for ext in (".png", ".webp")) if p.exists()]
    if not files:
        raise SystemExit(f"Capture not found: {CAPTURES / name}.png")
    image = load(files[0])
    if image.size != CAPTURE_SIZE:
        raise SystemExit(f"{files[0].name} is {image.width}x{image.height}. Captures must be 1600x960 at GUI scale 4.")
    return image


def scale(image: Image.Image, times: int) -> Image.Image:
    return image.resize((image.width * times, image.height * times), Image.NEAREST)


# --- Basic drawing ----------------------------------------------------------------------------

def stairs(width: int, height: int, cut: tuple = (4, 2, 1, 1)) -> Image.Image:
    """Mask of a box with stair corners. Sizes in grid units."""
    mask = Image.new("L", (width, height), 255)
    draw = ImageDraw.Draw(mask)
    for y, x in enumerate(cut):
        for x0, x1 in ((0, x - 1), (width - x, width - 1)):
            draw.line((x0, y, x1, y), 0)
            draw.line((x0, height - 1 - y, x1, height - 1 - y), 0)
    return mask


def shrink(mask: Image.Image, times: int = 1) -> Image.Image:
    padded = Image.new("L", (mask.width + 2, mask.height + 2), 0)
    padded.paste(mask, (1, 1))
    for _ in range(times):
        padded = padded.filter(ImageFilter.MinFilter(3))
    return padded.crop((1, 1, mask.width + 1, mask.height + 1))


def over(image: Image.Image, source: Image.Image, at: tuple = (0, 0), mask: Image.Image | None = None) -> None:
    if mask is not None:
        source = Image.composite(source, Image.new("RGBA", source.size, CLEAR), mask)
    layer = Image.new("RGBA", image.size, CLEAR)
    layer.paste(source, at)
    image.alpha_composite(layer)


def fill(image: Image.Image, mask: Image.Image, color: str, at: tuple = (0, 0)) -> None:
    mask = scale(mask, GRID)
    over(image, Image.new("RGBA", mask.size, rgba(color)), at, mask)


def box(image: Image.Image, x: int, y: int, width: int, height: int, layers: list, cut: tuple = (4, 2, 1, 1)) -> Image.Image:
    """Layers are (color, thickness) from outside to inside, the last one fills. Everything in grid units."""
    mask = stairs(width, height, cut)
    for color, thickness in layers:
        fill(image, mask, color, (x * GRID, y * GRID))
        if thickness:
            mask = shrink(mask, thickness)
    return mask


def drop(image: Image.Image, source: Image.Image, at: tuple, offset: int = 12) -> None:
    """Pastes an image with a hard shadow, like the panels of the phone."""
    shadow = Image.new("RGBA", source.size, CLEAR)
    shadow.paste(SHADOW, (0, 0), source.getchannel("A").point(lambda v: 255 if v > 128 else 0))
    over(image, shadow, (at[0] + offset, at[1] + offset))
    over(image, source, at)


# --- Text -------------------------------------------------------------------------------------

def font(family: int, pixel: int) -> ImageFont.FreeTypeFont:
    """Family 25 is for titles and 10 for the rest. Pixel is the size of one font pixel."""
    return ImageFont.truetype(str(HERE / f"fonts/Jersey{family}-Regular.ttf"), pixel * FONT_EM[family])


def text_width(content: str, family: int, pixel: int) -> float:
    return ImageDraw.Draw(Image.new("L", (4, 4))).textlength(content, font=font(family, pixel))


def text(image: Image.Image, at: tuple, content: str, family: int, pixel: int, color: str,
         shadow: int = 0, offset: int = 3, anchor: str = "ls") -> None:
    draw = ImageDraw.Draw(image)
    face = font(family, pixel)
    if shadow:
        draw.text((at[0] + offset, at[1] + offset), content, font=face, fill=rgba(BLACK, shadow), anchor=anchor)
    draw.text(at, content, font=face, fill=color, anchor=anchor)


def wrap(content: str, family: int, pixel: int, limit: int) -> list[str]:
    lines, current = [], ""
    for word in content.split():
        if current and text_width(f"{current} {word}", family, pixel) > limit:
            lines.append(current)
            current = word
        else:
            current = f"{current} {word}".strip()
    return lines + [current]


# --- Icons ------------------------------------------------------------------------------------

def icon_base(color: str) -> Image.Image:
    base = Image.new("RGBA", (36, 36), CLEAR)
    parts = TEXTURES / "gui/buttons/base"
    base.paste(rgba(theme(color)["primary"]), (0, 0), load(parts / "squircle_body.png").getchannel("A"))
    base.paste(rgba(darker(color, .55)), (0, 0), load(parts / "squircle_border.png").getchannel("A"))
    base.alpha_composite(load(parts / "squircle_sheen.png"))
    return base


def app_icon(name: str, color: str, times: int = 3) -> Image.Image:
    """Icon of an app: the name of a file in textures/gui/buttons/glyphs."""
    base = icon_base(color)
    base.alpha_composite(load(TEXTURES / f"gui/buttons/glyphs/{name}.png"))
    return scale(base, times)


def art_icon(art: Image.Image, color: str) -> Image.Image:
    base = scale(icon_base(color), 2)
    over(base, art, ((base.width - art.width) // 2, (base.height - art.height) // 2))
    return base


def bell() -> Image.Image:
    art = Image.new("RGBA", (12, 12), CLEAR)
    for y, row in enumerate(BELL):
        for x, char in enumerate(row):
            if char == "#":
                art.putpixel((x, y), (255, 255, 255, 255) if y < 8 else (201, 208, 222, 255))
    return art


def watch(color: str) -> Image.Image:
    primary = rgba(theme(color)["primary"])[:3]
    art = Image.new("RGBA", (16, 16), CLEAR)
    for index, light in enumerate((.62, .85, 1.08, 1.32), 1):
        tint = tuple(min(255, int(v * light)) for v in primary) + (255,)
        art.paste(Image.new("RGBA", (16, 16), tint), (0, 0), load(TEXTURES / f"item/smartwatch_shade{index}.png").getchannel("A"))
    art.alpha_composite(load(TEXTURES / "item/smartwatch.png"))
    return art


def title_icon(spec: str, color: str) -> Image.Image:
    """An app icon ("social"), the bell ("bell"), a watch ("watch:red") or an item ("item:red_smartphone")."""
    kind, _, value = spec.partition(":")
    if kind == "bell":
        return art_icon(scale(bell(), 3), color)
    if kind == "watch":
        return art_icon(scale(watch(value), 3), "gray")
    if kind == "item":
        return art_icon(scale(load(TEXTURES / f"item/{value}.png"), 3), "gray")
    return app_icon(spec, color, 2)


# --- Parts of a card --------------------------------------------------------------------------

def stripes(color: str, height: int) -> Image.Image:
    """The wallpaper of a phone theme as a single column, to be stretched sideways."""
    wallpaper = load(TEXTURES / f"gui/wallpapers/{color}_large.png")
    _, top, _, bottom = wallpaper.getbbox()
    return wallpaper.crop((60, top + 16, 61, bottom - 8)).resize((1, height), Image.NEAREST)


class Card:
    """A card with the stair border, the wallpaper of a theme and a darker left side for the text."""

    def __init__(self, color: str, height: int = 624, dark: float = .86, light: float = .30, split: float = .46):
        self.color = color
        self.image = Image.new("RGBA", (WIDTH, height), CLEAR)
        width, rows = WIDTH // GRID, (height - TOP_MARGIN) // GRID
        mask = stairs(width, rows)
        for tone in (INK, lighter(color, .62), darker(color, .35)):
            fill(self.image, mask, tone, (0, TOP_MARGIN))
            mask = shrink(mask)
        self.inside = scale(mask, GRID)

        shade = Image.new("L", (width, 1))
        for x in range(width):
            step = min(10, max(0, round((x / width - split + .12) / .22 * 10))) / 10
            shade.putpixel((x, 0), int(255 * (dark + (light - dark) * step)))
        navy = Image.new("RGBA", (width, rows), rgba(theme(color)["header_navy"]))
        back = Image.composite(navy, stripes(color, rows).resize((width, rows), Image.NEAREST), shade.resize((width, rows)))
        over(self.image, scale(back, GRID), (0, TOP_MARGIN), self.inside)

    def layer(self) -> Image.Image:
        return Image.new("RGBA", self.image.size, CLEAR)

    def paste_inside(self, layer: Image.Image) -> None:
        """Pastes a full size layer, cut by the border of the card."""
        mask = Image.new("L", self.image.size, 0)
        mask.paste(self.inside, (0, TOP_MARGIN))
        over(self.image, layer, (0, 0), mask)

    def title(self, content: str, icon: str | None = None, color: str | None = None) -> int:
        return plate(self.image, 10, 0, content, color or self.color, icon)

    def copy(self, content: str, chips: list[str], color: str | None = None, limit: int = 620) -> None:
        """Text and chips, centered between the title and the bottom of the card."""
        color, left, top = color or self.color, 13, 31
        lines = wrap(content, 10, 4, limit)
        rows = draw_chips(self.layer(), left, 0, chips, color, limit + 40) // 18 + 1
        size = len(lines) * 14 + 5 + rows * 18
        free = self.image.height // GRID - top - size
        if free < 0:
            print(f'  warning: the text "{content[:30]}..." does not fit, use fewer words or chips')
        y = top + free // 2 + 9
        for line in lines:
            text(self.image, (left * GRID, y * GRID), line, 10, 4, WHITE, 120)
            y += 14
        draw_chips(self.image, left, y - 5, chips, color, limit + 40)


def plate(image: Image.Image, x: int, y: int, content: str, color: str, icon: str | None = None,
          pixel: int = 3, center: bool = False) -> int:
    """Dark title plate over the border. Returns where it ends, in pixels."""
    side = 24 if icon else 0
    width = int(text_width(content, 25, pixel)) // GRID + 15 + side
    height = 13 + round(25 * pixel / GRID)
    if center:
        x -= width // 2
    box(image, x, y, width, height, [(INK, 1), (lighter(color, .72), 1), (darker(color, .55), 1), (PLATE, 0)], (3, 2, 1))
    if icon:
        art = title_icon(icon, color)
        over(image, art, ((x + 6) * GRID, y * GRID + (height * GRID - art.height) // 2))
    text(image, ((x + 7 + side) * GRID, y * GRID + (height * GRID + 25 * pixel) // 2), content, 25, pixel, CREAM, 150, 4)
    return (x + width) * GRID


def draw_chips(image: Image.Image, x: int, y: int, items: list[str], color: str, limit: int) -> int:
    left = x
    for item in items:
        width = int(text_width(item, 10, 3)) // GRID + 9
        if (left - x + width) * GRID > limit:
            left = x
            y += 18
        box(image, left, y, width, 15, [(lighter(color, .55), 1), (darker(color, .25), 0)], (2, 1))
        text(image, ((left + 5) * GRID, (y + 11) * GRID + 1), item, 10, 3, WHITE, 110)
        left += width + 3
    return y


def phone(name: str, color: str, home: bool = False, zoom: float | None = None) -> Image.Image:
    """Cuts the phone out of a capture, using its own frame as the mask."""
    left, top, width, height = HOME_AREA if home else APP_AREA
    frame = load(TEXTURES / f"gui/{'' if home else 'large_'}smartphone_{color}.png")
    wallpaper = load(TEXTURES / f"gui/wallpapers/{color}{'' if home else '_large'}.png")
    mask = ImageChops.lighter(frame.getchannel("A"), wallpaper.getchannel("A")).point(lambda v: 255 if v > 200 else 0)
    cut = capture(name).crop((left, top, left + width, top + height))
    cut.putalpha(mask.resize((width, height), Image.NEAREST))
    cut = cut.crop(cut.getbbox())
    return cut.resize((round(cut.width * zoom), round(cut.height * zoom)), Image.LANCZOS) if zoom else cut


def window(image: Image.Image, name: str, corner: tuple, zoom: float, x: int, y: int, width: int, height: int, color: str) -> None:
    """A framed piece of a capture. Corner is in pixels of the capture and the rest in grid units."""
    size = (width * GRID, height * GRID)
    shot = capture(name)
    right, bottom = corner[0] + int(size[0] / zoom), corner[1] + int(size[1] / zoom)
    hidden = 2 * GRID / zoom  # the border of the window covers this much
    if right > shot.width + hidden or bottom > shot.height + hidden:
        print(f"  warning: the window goes past the capture {name} ({right}x{bottom}), move the corner or raise the zoom")
    shot = shot.crop((*corner, right, bottom)).resize(size, Image.NEAREST if zoom == int(zoom) else Image.LANCZOS)
    at = (x * GRID, y * GRID)
    mask = stairs(width, height)
    over(image, Image.new("RGBA", size, SHADOW), (at[0] + 12, at[1] + 12), scale(mask, GRID))
    for tone in (INK, lighter(color, .72)):
        fill(image, mask, tone, at)
        mask = shrink(mask)
    over(image, shot, at, scale(mask, GRID))
