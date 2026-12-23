# Datapack Action API

Add custom action buttons to the Cobblemon Smartphone using JSON files — no coding required. Actions can execute commands, call built-in smartphone functions, have cooldowns, require specific mods, and be locked behind smartphone upgrades.

> [!TIP]
> You can also build actions, custom UI screens, and SD Card / crafting recipes visually using **[Cobblemon Smartphone Studio](https://cobblemon-smartphone-studio.vercel.app/)** ([Guide](studio.md)).

## Quick Start

Create a JSON file in any datapack or resource pack under:

```
data/<namespace>/smartphone_actions/<name>.json
```

**Minimal example** — adds a button that runs a command:

```json
{
  "id": "mypack:hello",
  "texture": "mypack:textures/gui/buttons/hello.png",
  "hover_texture": "mypack:textures/gui/buttons/hello_hover.png",
  "commands": ["say Hello from smartphone!"]
}
```

Restart the server or run `/reload` — the button appears automatically.

## JSON Format Reference

### Required Fields

| Field | Type | Description |
|---|---|---|
| `id` | String | Unique identifier. **Must** follow `<namespace>:<path>` format (e.g., `mypack:my_action`). |
| `texture` | String | Texture for the button. Format: `<namespace>:textures/gui/buttons/<file>.png`. Size: 36×36 pixels. Optional if `glyph` is set. |
| `hover_texture` | String | Texture shown on mouse hover. Same format as `texture`. Optional if `glyph` is set. |

Every action must define at least one entry in `commands`, `functions`, `use_items`, or `patchouli_book`.

### Optional Fields

| Field | Type | Default | Description |
|---|---|---|---|
| `glyph` | String | `null` | Glyph mask texture (36×36, white on transparent). When set, the icon is rendered dynamically like the built-in apps: tinted to the active theme over the theme-tinted squircle, brightening on hover. `texture` / `hover_texture` are then not drawn. A theme `app_icons` override for this action still takes priority. See [Glyph Icons](#glyph-icons). |
| `commands` | String[] | `[]` | Commands executed as the player when the button is clicked. |
| `functions` | String[] | `[]` | Built-in smartphone functions executed when the button is clicked. See [Built-in Functions](#built-in-functions). |
| `use_items` | Object[] | `[]` | Items to simulate using when the button is clicked, as if right-clicked in the air. See [Simulated Item Use](#simulated-item-use). |
| `patchouli_book` | String | `null` | Registry ID of a Patchouli guidebook to open (e.g. `"my-mod:guidebookid"`). Requires the Patchouli mod. Alternate names accepted: `patchouli_id`, `patchouliBook`, `patchouliId`. |
| `order` | Integer | `0` | Sort order. Lower numbers appear first. |
| `cooldown_seconds` | Integer | `0` | Cooldown in seconds between uses. `0` = no cooldown. |
| `require_mod` | String | `null` | Mod ID required for this action. If the mod is not loaded, the action is completely hidden. |
| `require_upgrade` | String | `null` | Upgrade NBT key required on the smartphone. The action is hidden unless the player's smartphone has this upgrade installed, unless the action ID is listed in `ignoreUpgrades` in the mod config. See [Upgrade Support](#upgrade-support). |

### Glyph Icons

Instead of finished `texture` / `hover_texture` images, an action can provide a single `glyph` mask and let the
smartphone automatically render it in the current theme colors. The glyph is a 36×36 PNG, white on transparent.
The smartphone applies the theme's primary color and hover brightness automatically.

```json
{
  "id": "mypack:hello",
  "glyph": "mypack:textures/gui/glyphs/hello.png",
  "commands": ["say Hello from smartphone!"]
}
```

The mod's own glyphs can be reused, e.g. `"glyph": "cobblemon_smartphone:textures/gui/buttons/glyphs/heal.png"`.

## Built-in Functions

The `functions` field exposes features that cannot normally be implemented with datapack commands.

| Function | Behavior |
|---|---|
| `open_pc` | Opens the player's Cobblemon PC. |
| `heal_party` | Heals the player's Cobblemon party. |
| `open_pokedex` | Opens the Cobblemon Pokédex. |
| `open_ender_chest` | Opens the player's Ender Chest. |
| `open_pokenav` | Opens CobbleNav's PokéNav when available. |
| `open_waystone` | Opens the Waystones destination interface when available. |
| `open_cobbledollars_shop` | Opens the CobbleDollars shop when available. |

Built-in functions invoked from datapack actions are independent of the mod's feature toggles (`features.enablePC`, `features.enableHeal`, etc.) and native button cooldowns. Those settings only affect the built-in smartphone actions; datapack actions rely on their own `cooldown_seconds` and `require_upgrade` fields. Note: `open_waystone` and `open_pokenav` still require the corresponding smartphone upgrade, since they depend on it to simulate the item use.

Example — custom PC button without commands:

```json
{
  "id": "mypack:portable_pc",
  "texture": "mypack:textures/gui/buttons/pc.png",
  "hover_texture": "mypack:textures/gui/buttons/pc_hover.png",
  "functions": ["open_pc"],
  "cooldown_seconds": 10
}
```

Functions and commands can be combined. Functions execute first, followed by commands in their listed order:

```json
{
  "id": "mypack:healing_service",
  "texture": "mypack:textures/gui/buttons/heal.png",
  "hover_texture": "mypack:textures/gui/buttons/heal_hover.png",
  "functions": ["heal_party"],
  "commands": [
    "playsound minecraft:block.beacon.activate player @s",
    "tellraw @s {\"text\":\"Your party was sent to the healing service!\",\"color\":\"green\"}"
  ]
}
```

Built-in functions use the same server-side checks, feature toggles, battle restrictions, mod requirements, and upgrade requirements as the original smartphone buttons. They do not consume or check the official button cooldown; datapack actions use only their own `cooldown_seconds`.

Example — Patchouli guidebook button:

```json
{
  "id": "mypack:guidebook",
  "texture": "mypack:textures/gui/buttons/guide.png",
  "hover_texture": "mypack:textures/gui/buttons/guide_hover.png",
  "patchouli_book": "my_mod:guidebook_id",
  "cooldown_seconds": 1
}
```

## Simulated Item Use

The `use_items` field triggers an item's right-click behavior without the player holding it — a "portable" version of the item. This is the same mechanism used internally by the `open_pokenav` and `open_waystone` functions, exposed so any item can be driven from data.

Each entry is an object:

| Field | Type | Default | Description |
|---|---|---|---|
| `id` | String | — | Registry id of the item, `<namespace>:<path>` (e.g. `cobblemon:poke_flute`). Required. |
| `mode` | String | `"use"` | `"use"` calls the item's right-click behavior (`Item.use`). `"finish_using"` triggers the completion behavior (`Item.finishUsingItem`) — needed by items like the Waystones warp stone that open on release rather than on click. |

**Example** — a button that acts as a portable version of a mod item:

```json
{
  "id": "mypack:portable_flute",
  "texture": "mypack:textures/gui/buttons/flute.png",
  "hover_texture": "mypack:textures/gui/buttons/flute_hover.png",
  "use_items": [
    { "id": "cobblemon:poke_flute", "mode": "use" }
  ],
  "require_mod": "cobblemon",
  "cooldown_seconds": 30
}
```

### How It Works

A temporary, synthetic copy of the item is placed in the player's main hand, its use behavior runs server-side, then the player's original hand item is restored. The player is **not** required to own the item, and their real inventory is never consumed or modified.

### Limitations

- **Air-use items only** — this simulates right-clicking in the air (`Item.use` / `Item.finishUsingItem`). Items whose behavior lives in `useOn` (need a targeted block), or that require charge-up (bow, trident, crossbow), will not work correctly.
- **Server-side effects only** — the simulation runs on the server. Items that open a GUI client-side (they gate on `level.isClientSide`), such as the Cobblemon Pokédex, do nothing when driven this way. Use the matching built-in `function` instead (e.g. `open_pokedex`, `open_pc`). A good rule of thumb: if the item's effect is a world action (throw, teleport, consume) it works; if it's "opens a screen", use a function.
- **No block interactions** — activating a block in the world is not supported. To open a block-backed GUI, use a built-in `function` where one exists (e.g. `open_ender_chest`).
- **Real-stack data ignored** — the synthetic stack has default NBT and a count of 1. Behavior that depends on the player's actual stack (custom components, count) will not reflect their real item.
- **Item must be registered** — if the `id` is missing from the item registry, the entry is skipped and a warning is logged. Set `require_mod` so the whole action is hidden when the item's mod is absent.

Execution order within an action: `functions` run first, then `use_items` (in listed order), then `commands`.

## Upgrade Support

The `require_upgrade` field locks an action behind a smartphone upgrade. When set, the button only appears if the player's smartphone has the corresponding upgrade NBT tag.

Server owners can bypass upgrade requirements per action by adding action IDs to `ignoreUpgrades` in `config/cobblemon_smartphone.json`. Listed datapack actions with `require_upgrade` appear and can be clicked without the matching smartphone upgrade. Other requirements, such as `require_mod`, still apply.

### How It Works

1. A smithing recipe adds an NBT tag to the smartphone (see [Smithing Recipe Format](README.md#upgrade-smithing-recipe-format))
2. The action JSON specifies `"require_upgrade": "upgrade_<name>"`
3. The game checks the player's smartphone for the upgrade before showing the button

### Example: Action Locked Behind an Upgrade

**Step 1** — Create the action JSON:

```json
{
  "id": "mypack:portal",
  "texture": "mypack:textures/gui/buttons/portal.png",
  "hover_texture": "mypack:textures/gui/buttons/portal_hover.png",
  "commands": ["execute in minecraft:the_nether run tp @s 0 80 0"],
  "require_upgrade": "upgrade_portal",
  "cooldown_seconds": 60
}
```

**Step 2** — Create the smithing recipe (`data/mypack/recipe/portal_upgrade.json`):

```json
{
  "type": "minecraft:smithing_transform",
  "fabric:load_conditions": [
    { "condition": "fabric:all_mods_loaded", "values": ["mypack"] }
  ],
  "neoforge:conditions": [
    { "type": "neoforge:mod_loaded", "modid": "mypack" }
  ],
  "template": { "item": "cobblemon:upgrade" },
  "base": { "tag": "cobblemon_smartphone:smartphones" },
  "addition": { "item": "minecraft:ender_pearl" },
  "result": {
    "id": "cobblemon_smartphone:red_smartphone",
    "count": 1,
    "components": {
      "minecraft:custom_data": {
        "cobblemon_smartphone:upgrades": {
          "upgrade_portal": true
        }
      }
    }
  }
}
```

**Result**: By default, the player must use `cobblemon:upgrade` + their smartphone + an ender pearl in a smithing table. After upgrading, the portal button appears on their smartphone. If `"mypack:portal"` is listed in `ignoreUpgrades`, the portal button appears without this smithing upgrade.

### NBT Structure

Upgrades are stored in the smartphone's `custom_data` component:

```
minecraft:custom_data
  └── cobblemon_smartphone:upgrades
        ├── upgrade_portal: true
        ├── upgrade_pokenav: true
        └── upgrade_waystone: true
```

The `require_upgrade` value in your JSON must match the boolean key inside `cobblemon_smartphone:upgrades`.

## Complete Example

An action that:
- Requires the `thermodynamics` mod
- Requires a smartphone upgrade
- Has a cooldown
- Runs multiple commands with command context

```json
{
  "id": "thermo:heat_scanner",
  "texture": "thermo:textures/gui/buttons/heat_scanner.png",
  "hover_texture": "thermo:textures/gui/buttons/heat_scanner_hover.png",
  "commands": [
    "tellraw @s {\"text\":\"Scanning temperature...\",\"color\":\"gold\"}",
    "execute as @s at @s run thermo:scan_temp"
  ],
  "order": 50,
  "cooldown_seconds": 30,
  "require_mod": "thermodynamics",
  "require_upgrade": "upgrade_heat_scanner"
}
```

## Texture Guidelines

- Button size: **36×36 pixels**
- Format: PNG
- Location: `assets/<namespace>/textures/gui/buttons/`
- The hover texture should be a highlighted/glowing version of the base texture
- Use the same namespace as your action `id` for consistency

## Limitations

- **Registered functions only** — `functions` can only use the identifiers listed above. Unknown identifiers are ignored and logged by the server.
- **Other custom GUIs** — Interfaces not exposed as built-in functions still require the [Mod API](mod-api.md).
- **Permission level 2** — Commands run at permission level 2 (bypasses spawn protection, etc.). Use command modifiers like `execute as @s` when needed.

## Troubleshooting

| Problem | Solution |
|---|---|
| Button not appearing | Check `require_mod` — is the mod installed? Check `require_upgrade` — is the smartphone upgraded, or is this action ID listed in `ignoreUpgrades`? Verify the JSON file is in `smartphone_actions/` folder. Run `/reload`. |
| Command not running | Commands execute as the player. Ensure the player has permission for the command. Check server logs for errors. |
| Function not running | Verify the function identifier against the table above and check whether its native feature, mod, cooldown, battle, or upgrade requirements allow it. |
| Texture not showing | Verify the texture path matches `<namespace>:textures/gui/buttons/<file>.png`. Check the file exists in your assets. |
| Cooldown not working | `cooldown_seconds` must be a positive integer. Zero = no cooldown. |

---

## Custom HD / Pixel UI Screens (`smartphone_screens/`)

Datapacks can also define full interactive smartphone screens under:

```
data/<namespace>/smartphone_screens/<name>.json
```

Screens automatically adapt to both **HD** and **Pixel** UI styles, theme colors, and user scale.

### Available UI Components (`type`)

| Category | `type` | Key Fields |
|---|---|---|
| **Layout** | `column`, `row`, `stack`, `grid`, `card`, `scroll`, `spacer`, `divider` | `gap`, `padding`, `width`, `height`, `columns`, `scroll_id`, `for_each` |
| **Layout (Modern)** | `app_header` (`header`) | `title`, `subtitle`, `icon`, `color`, `children` (trailing actions) |
| **Layout (Modern)** | `flow_row` (`wrap`) | `h_gap`, `v_gap`, `line_align`, `cross_align`, `children` |
| **Layout (Modern)** | `accordion` (`collapsible`) | `title`, `subtitle`, `icon`, `state_key`, `expanded`, `on_change`, `children` |
| **Layout (Modern)** | `list_tile` | `title`, `subtitle`, `icon`, `color`, `trailing_text`, `show_chevron`, `on_click`, `children` |
| **Navigation** | `tabs` | `tabs`, `state_key`, `active_id`, `style` (`"pills"`, `"bottom_nav"`, `"floating_dock"`), `on_change` |
| **Controls** | `button`, `pill`, `checkbox`, `text_input` | `label`, `icon`, `variant`, `enabled`, `checked`, `input_id`, `placeholder`, `multiline` |
| **Controls (Modern)** | `switch` | `label`, `checked`, `state_key`, `enabled`, `on_change` |
| **Controls (Modern)** | `slider` | `label`, `value`, `min`, `max`, `step`, `show_value`, `state_key`, `enabled`, `on_change` |
| **Controls (Modern)** | `number_stepper` (`stepper`) | `label`, `value`, `min`, `max`, `step`, `state_key`, `enabled`, `on_change` |
| **Controls (Modern)** | `segmented_control` (`segmented`) | `options` (`id`, `label`, `icon`), `selected_id`, `state_key`, `enabled`, `on_change` |
| **Feedback & Data** | `text`, `icon`, `image`, `avatar`, `item_icon`, `pokemon_view`, `progress_bar` | `text`, `size`, `weight`, `color`, `species`, `aspects`, `item`, `progress` |
| **Feedback (Modern)** | `badge` (`chip`) | `label`, `icon`, `variant` (`primary`, `success`, `warning`, `danger`, `neutral`, `gold`) |
| **Feedback (Modern)** | `stat_bar` | `label`, `value`, `max_value`, `value_text`, `fill_color`, `track_color` |
| **Feedback (Modern)** | `empty_state` | `title`, `description`, `icon`, `action_label`, `action_icon`, `on_click` |

### Client Effects & Toast Notifications

Inside an action's `effects` list, you can display temporary on-screen notifications using `"toast"`:

```json
{
  "type": "toast",
  "text": "Saved settings for {player.name}!",
  "kind": "success",
  "icon": "CHECK",
  "duration_ms": 2600
}
```

Supported `kind` values: `info`, `success`, `warning`, `error`. Inline shortcut `"toast:Saved!"` is also supported in `on_click`.

### Built-in Vector / Pixel Icons (`icon`)

`FEED`, `MESSAGE`, `PLUS`, `MINUS`, `BELL`, `SEND`, `PHONE`, `TRASH`, `HEART`, `HEART_FILLED`, `BACK`, `CLOSE`, `SEARCH`, `USER`, `USERS`, `FLAG`, `GLOBE`, `CHECK`, `IMAGE`, `SPARKLES`, `CAMERA`, `POLL`, `SWORDS`, `TRADE`, `CHEVRON_DOWN`, `CHEVRON_UP`, `CHEVRON_RIGHT`, `SETTINGS`, `FILTER`, `REFRESH`, `STAR`, `STAR_FILLED`, `INFO`, `WARNING`, `LOCK`, `EDIT`, `COMPASS`, `WATCH`.
