#!/usr/bin/env python3
"""
Draws the images of the project page (Modrinth and CurseForge) into docs/page.

    python3 scripts/page_cards/cards.py                  every image
    python3 scripts/page_cards/cards.py social gps       only these
    python3 scripts/page_cards/cards.py --out /tmp/test  into another folder

See README.md in this folder to add a new card.
"""

from __future__ import annotations

import argparse
from pathlib import Path

from PIL import Image

from kit import (
    CLEAR, CREAM, GRID, INK, PLATE, ROOT, TEXTURES, WHITE, WIDTH, Card, app_icon, box, capture, darker, drop, fill, lighter,
    load, over, phone, plate, rgba, scale, shrink, stairs, stripes, text, text_width, theme, window,
)

# Cards with a phone on the right. The color has to be the one of the phone in the capture.
PHONE_CARDS = {
    "social": dict(color="blue", title="Social", icon="social", capture="p_social",
                   text="A social network inside your world.",
                   chips=["Posts & polls", "Photos", "Messages", "Voice calls", "Remote battles", "Trades"]),
    "pokeinfo": dict(color="red", title="PokéInfo", icon="pokeinfo", capture="p_pokeinfo",
                     text="A Pokémon wiki that opens in game.",
                     chips=["Base stats", "Spawns", "Evolutions", "Moves", "Type defenses"]),
    "tm-cloud": dict(color="purple", title="TM Cloud", icon="tm_cloud", capture="p_tm",
                     text="Store your TMs and teach moves from the phone.",
                     chips=["Party filter", "Search by type", "Portable TM Machine"]),
    "gps": dict(color="green", title="GPS", icon="gps", capture="p_gps",
                text="Track any biome or structure.",
                chips=["3D compass", "Distance", "Coordinates", "Modded biomes"]),
    "app-store": dict(color="light_blue", title="App Store", icon="app_store", capture="p_store",
                      text="Craft SD Cards and install new apps.",
                      chips=["12 SD Cards", "3 batteries", "Datapack apps"]),
}

# Cards with a window to the world. Corner is the top left point of the capture that shows in the window.
SCENE_CARDS = {
    "smartwatch": dict(color="red", title="Smartwatch", icon="watch:red", capture="w_first", corner=(468, 46), zoom=.66,
                       text="Hold a key and a hologram opens over your wrist.",
                       chips=["8 favorites", "16 colors", "Wrist slot", "Controller support"]),
    "notifications": dict(color="light_blue", title="Notifications", icon="bell", capture="n_multi", corner=(484, 0), zoom=1,
                          text="Messages, invites and calls on your screen.",
                          chips=["Accept with a key", "Message preview", "Do Not Disturb"],
                          extra=dict(capture="n_call", area=(546, 18, 1056, 180), at=(1000, 396))),
    "rotom": dict(color="orange", title="Rotom Phone", icon="rotom", capture="re1", corner=(250, 208), zoom=1,
                  text="Fuse your Rotom with the phone and it follows you around.",
                  chips=["Radar", "Shiny alert", "Auto Pokédex scanner"]),
    "drone": dict(color="yellow", title="Rotom Drone", icon="rotom", capture="d_self2", corner=(0, 0), zoom=.475, size=(190, 114),
                  text="Fly your Rotom and take photos from above.",
                  chips=["Range limit", "Visible to others", "Aerial photos"]),
}

# The "What's new" banner: always three panels, each one a scene, cards of the HUD or a list of apps.
NEWS = dict(version="2.7.0", background="bg1", panels=[
    dict(title="Smartwatch", color="red", scene="w_first", corner=(300, 14), zoom=.48),
    dict(title="Notifications", color="light_blue", cuts=[("n_multi", (550, 18, 1055, 192)), ("n_call", (552, 18, 1050, 180))]),
    dict(title="New apps", color="purple", apps=[("tm_cloud", "TM Cloud", "purple"), ("tm_machine", "TM Machine", "magenta"), ("world_map", "World Map", "green")]),
])

# Every app of the phone: icon, name and color
APPS = [
    ("heal", "Heal", "red"), ("pc", "PC", "blue"), ("cloud", "Ender Chest", "purple"),
    ("pokedex", "Pokédex", "red"), ("pokeinfo", "PokéInfo", "orange"), ("social", "Social", "blue"),
    ("rotom", "Rotom", "orange"), ("gps", "GPS", "green"), ("structure_compass", "Structures", "lime"),
    ("crafting", "Crafting", "brown"), ("tm_cloud", "TM Cloud", "purple"), ("tm_machine", "TM Machine", "magenta"),
    ("calendar", "Calendar", "pink"), ("notes", "Notes", "yellow"), ("calculator", "Calculator", "cyan"),
    ("app_store", "App Store", "light_blue"), ("world_map", "World Map", "green"), ("waystone", "Waystones", "magenta"),
    ("pokenav", "PokéNav", "red"), ("fishnav", "FishingNav", "cyan"), ("cobbledollars", "Shop", "yellow"),
    ("trainer", "Trainer Card", "orange"), ("toms_storage", "Storage", "brown"), ("ae2", "AE2", "purple"),
]

# Link buttons: text, color and icon
BUTTONS = {
    "btn-studio": ("Open Studio", "purple", "app_store"),
    "btn-wiki": ("Read the Wiki", "blue", "notes"),
    "btn-issues": ("Report a Bug", "red", "social"),
}

DYES = "white light_gray gray black brown red orange yellow lime green cyan light_blue blue purple magenta pink".split()


def warn_title(end: int, limit: int, title: str) -> None:
    if end > limit:
        print(f'  warning: the title "{title}" covers the picture by {end - limit} px, use a shorter one')


def phone_card(color: str, title: str, icon: str, capture: str, text: str, chips: list[str], home: bool = False) -> Image.Image:
    card = Card(color)
    layer = card.layer()
    cut = phone(capture, color, home)
    left = WIDTH - cut.width - (170 if home else 28)
    drop(layer, cut, (left, 52))
    card.paste_inside(layer)
    warn_title(card.title(title, icon), left, title)
    card.copy(text, chips)
    return card.image


def scene_card(color: str, title: str, icon: str, capture: str, corner: tuple, zoom: float, text: str, chips: list[str],
               size: tuple = (188, 132), extra: dict | None = None) -> Image.Image:
    card = Card(color)
    left = WIDTH // GRID - size[0] - 9
    window(card.image, capture, corner, zoom, left, 15 + (132 - size[1]) // 2, *size, color)
    if extra:
        drop(card.image, hud_cut(extra["capture"], extra["area"]), extra["at"])
    warn_title(card.title(title, icon), left * GRID + 40, title)
    card.copy(text, chips)
    return card.image


def hud_cut(name: str, area: tuple) -> Image.Image:
    return capture(name).crop(area)


def productivity() -> Image.Image:
    card = Card("cyan", dark=.55, light=.55)
    layer = card.layer()
    for index, (name, color) in enumerate((("p_calendar", "pink"), ("p_notes", "yellow"), ("p_calculator", "cyan"))):
        drop(layer, phone(name, color, zoom=.63), (24 + index * 520, 148))
    card.paste_inside(layer)
    card.title("Calendar, Notes & Calculator", "calendar")
    return card.image


def colors() -> Image.Image:
    card = Card("black", dark=.80, light=.45)
    for index, dye in enumerate(DYES):
        x, y = 178 + index % 4 * 53, 15 + index // 4 * 34
        box(card.image, x, y, 50, 32, [(INK, 1), (lighter(dye, .35), 1), (darker(dye, .30), 0)], (2, 1))
        drop(card.image, scale(load(TEXTURES / f"item/{dye}_smartphone.png"), 7), (x * GRID + 44, y * GRID + 8), 6)
    card.title("16 Colors", "item:lime_smartphone", "white")
    card.copy("Dye your phone any time. Apps and data stay in it.", ["16 themes", "3D skins", "Hotkeys", "App order"], "gray", 600)
    return card.image


def styles() -> Image.Image:
    card = Card("blue", split=.40)
    layer = card.layer()
    for index, (name, label) in enumerate((("p_social", "Pixel"), ("h_social", "HD"))):
        cut, left = phone(name, "blue", zoom=.565), 632 + index * 476
        drop(layer, cut, (left, 84))
        width = int(text_width(label, 25, 2)) // GRID + 12
        x = (left + cut.width // 2) // GRID - width // 2
        box(layer, x, 129, width, 20, [(INK, 1), (CREAM, 1), (PLATE, 0)], (2, 1))
        text(layer, (x * GRID + width * GRID // 2, 129 * GRID + 65), label, 25, 2, CREAM, anchor="ms")
    card.paste_inside(layer)
    card.title("Pixel or HD", "item:blue_smartphone")
    card.copy("Pick the look you like. Change it any time.", ["Every app", "UI scale", "Classic textures"], limit=520)
    return card.image


def apps() -> Image.Image:
    rows = (len(APPS) + 5) // 6
    card = Card("black", 172 + rows * 166, dark=.55, light=.55)
    for index, (icon, name, color) in enumerate(APPS):
        x, y = 40 + index % 6 * 254 + 125, 152 + index // 6 * 166
        drop(card.image, app_icon(icon, color), (x - 54, y), 6)
        text(card.image, (x, y + 142), name, 10, 3, WHITE, 140, anchor="ms")
    card.title("All in one phone", "item:red_smartphone", "white")
    return card.image


def whats_new() -> Image.Image:
    height, top, rows, columns = 720, 62, 104, 122
    image = Image.new("RGBA", (WIDTH, height), CLEAR)
    mask = stairs(WIDTH // GRID, height // GRID)
    for tone in (INK, "#f1dfe8", "#5b3a55"):
        fill(image, mask, tone)
        mask = shrink(mask)
    over(image, capture(NEWS["background"]).crop((0, 90, WIDTH, 90 + height)), (0, 0), scale(mask, GRID))
    over(image, Image.new("RGBA", image.size, (20, 16, 40, 70)), (0, 0), scale(mask, GRID))
    plate(image, WIDTH // GRID // 2, 7, f"What's new in {NEWS['version']}", "pink", pixel=4, center=True)

    for index, panel in enumerate(NEWS["panels"]):
        x, color = 10 + index * 129, panel["color"]
        left, start = x * GRID, top * GRID
        if "scene" in panel:
            window(image, panel["scene"], panel["corner"], panel["zoom"], x, top, columns, rows, color)
        else:
            mask = stairs(columns, rows)
            for tone in (INK, lighter(color, .72)):
                fill(image, mask, tone, (left, start))
                mask = shrink(mask)
            back = stripes(color, rows).resize((columns, rows))
            back = Image.blend(back, Image.new("RGBA", back.size, rgba(theme(color)["header_navy"])), .55)
            over(image, scale(back, GRID), (left, start), scale(mask, GRID))
        for row, (name, area) in enumerate(panel.get("cuts", [])):
            cut = hud_cut(name, area)
            cut = cut.resize((444, round(444 * cut.height / cut.width)), Image.LANCZOS)
            drop(image, cut, (left + 22, start + 78 + row * 168), 6)
        for row, (icon, name, tint) in enumerate(panel.get("apps", [])):
            y = start + 76 + row * 110
            drop(image, app_icon(icon, tint, 2), (left + 70, y), 6)
            text(image, (left + 168, y + 52), name, 10, 4, WHITE, 140)
        plate(image, x + columns // 2, top - 12, panel["title"], color, pixel=2, center=True)
    return image


def button(content: str, color: str, icon: str) -> Image.Image:
    width = int(text_width(content, 25, 2)) // GRID + 40
    image = Image.new("RGBA", (width * GRID, 100), CLEAR)
    box(image, 0, 0, width, 25, [(INK, 1), (lighter(color, .72), 1), (darker(color, .15), 0)], (3, 2, 1))
    over(image, app_icon(icon, color, 2), (20, 14))
    text(image, (108, 76), content, 25, 2, WHITE, 140, 4)
    return image


def images() -> dict:
    made = {name: lambda d=data: phone_card(**d) for name, data in PHONE_CARDS.items()}
    made |= {name: lambda d=data: scene_card(**d) for name, data in SCENE_CARDS.items()}
    made |= {name: lambda d=data: button(*d) for name, data in BUTTONS.items()}
    return made | {"productivity": productivity, "colors": colors, "styles": styles, "apps": apps, "whats-new": whats_new}


def main() -> None:
    every = images()
    parser = argparse.ArgumentParser(description="Draws the images of the project page.")
    parser.add_argument("names", nargs="*", metavar="name", help=", ".join(every))
    parser.add_argument("--out", type=Path, default=ROOT / "docs/page")
    options = parser.parse_args()
    unknown = [name for name in options.names if name not in every]
    if unknown:
        parser.error(f"unknown image: {', '.join(unknown)}. Choose from: {', '.join(every)}")
    options.out.mkdir(parents=True, exist_ok=True)
    for name in options.names or every:
        print(name)
        every[name]().save(options.out / f"{name}.png", optimize=True)


if __name__ == "__main__":
    main()
