# Smartwatch

The smartwatch is a wrist companion for the smartphone. Hold a key and the arm rises while the watch projects a hologram with your apps, so you can open one without going through the phone's home screen.

It needs a smartphone: carry both. Apps opened from the watch follow the same rules as on the phone (upgrades, cooldowns, energy and disabled features).

## Getting One

Craft it with two apricorns of the color you want (black, blue, green, pink, red, white or yellow), an iron ingot, an amethyst shard and redstone:

| | | |
|:---:|:---:|:---:|
| | Apricorn | |
| Iron Ingot | Amethyst Shard | Redstone |
| | Apricorn | |

Combine a finished watch with a dye to change it to any of the 16 colors.

## Wearing It

| Installed mod | Where it goes |
|---|---|
| Trinkets, Curios or Accessories | Its own wrist slot. It also works from the inventory, but then it only shows on the arm while the wheel is open. |
| None | Anywhere in the inventory. Carrying it is wearing it. |

The watch is shown on the arm that doesn't hold the tools, and other players see it and its hologram.

## Using the Wheel

| Input | Result |
|---|---|
| Hold **Z** | Raise the arm and open the wheel. The key can be changed in *Options > Controls > Cobblemon Smartphone*. |
| Move the mouse | Aim at an app |
| Release the key, or left click | Open the aimed app |
| Release in the center, or right click | Close the wheel |
| Scroll | Go to the next page of apps |

### With a Controller

Xbox, PlayStation and other controllers work through the optional [Controlify](https://modrinth.com/mod/controlify) mod. Only the player installs it, never the server. All in-game buttons are already taken, so first choose one for **Smartwatch Wheel (Hold)** in Controlify's settings, under *Controls > Cobblemon Smartphone*. The D-pad is a good place, because the thumb that aims stays free. If the name turns red, another action uses the same button: move or clear that one.

| Input | Result |
|---|---|
| Hold the chosen button | Raise the arm and open the wheel |
| Camera stick (right) | Aim at an app. The camera stays still. |
| Release the button, or attack (RT / R2) | Open the aimed app |
| B / ○, use (LT / L2), or release with the stick at rest | Close the wheel |
| LB and RB / L1 and R1 | Go to the previous or next page of apps |

On the phone's screens, Controlify's cursor turns on by itself.

### Pages

The first page has your 8 favorites, each always in the same place. The other pages have the remaining apps, in the order of the phone's home screen and without the hidden ones.

## Choosing the Favorites

Open **Settings > Watch** on the smartphone, or pick an empty favorite on the wheel. Click an app or drag it to a place on the wheel, and drag it off the wheel to remove it.

The favorites are the same 8 slots as the Quick Action hotkeys: an app placed on favorite 1 also opens with the *Quick Action 1* key, when one is set.

## Disabling It

Set `enableSmartwatch` to `false` in the [mod configuration](README.md#mod-configuration) and restart:

```json
{
  "features": {
    "enableSmartwatch": false
  }
}
```

On a server, only the server's value counts, for every player. While disabled, the wheel doesn't open, the watch isn't shown on anyone's arm and its tooltip says so. The item, its slot and its recipes stay in the game, so nobody loses a watch if the option changes. To remove the recipes too, override them with a datapack.
