# Social Emojis & Custom Emotes

Smartphone Social renders full-color Unicode emojis using the bundled **Twemoji COLR** font (`assets/cobblemon_smartphone/fonts/emoji.ttf`) across posts, comments, direct messages, text inputs, profile bios, and trainer statuses — and also supports custom image/animated emotes.

## Using Emojis

- Click the **Emoji** button (smiley icon) in Post Compose, Comments, or Direct Messages to open the picker.
- Paste or type any standard Unicode emoji directly (e.g. `😀`, `🔥`, `❤️`, `🎉`, `✨` via Windows `Win + .` or macOS `Cmd + Ctrl + Space`).
- Type shortcodes using `:name:` syntax (e.g. `:fire:`, `:joy:`, `:heart:`, or custom `:my_emote:`).

## Replacing the Emoji Font (Resource Pack)

To swap the entire Unicode emoji style, replace `assets/cobblemon_smartphone/fonts/emoji.ttf` in a resource pack with any OpenType `COLR/CPAL` (v0) TrueType emoji font and press **F3 + T**.

## Adding Custom Emotes

You can add custom image or animated emotes (vertical sprite strips) in three ways. Press **F3 + T** in-game to reload resource packs and pick up changes immediately.

### 1. Resource Pack Auto-Discovery (Easiest for Servers & Modpacks)

Drop any `.png` file into:

```text
assets/<your_namespace>/textures/gui/social/emotes/<emote_id>.png
```

For example, `assets/my_server/textures/gui/social/emotes/pikachu_wave.png` is automatically registered as `:pikachu_wave:` in the **Custom** category.

### 2. Resource Pack JSON Manifest (Aliases, Categories & Animations)

Create a JSON file at:

```text
assets/<your_namespace>/social_emotes/<pack_name>.json
```

Example:

```json
{
  "emotes": [
    {
      "id": "pikachu_wave",
      "label": "Pikachu Wave",
      "category": "custom",
      "texture": "my_server:textures/gui/social/emotes/pikachu_wave.png",
      "aliases": ["pika", "wave"],
      "frames": 4,
      "frameTimeMs": 120,
      "scale": 1.15
    }
  ]
}
```

#### Fields

| Field | Required | Default | Description |
| --- | --- | --- | --- |
| `id` | Yes | — | Shortcode identifier (`[a-z0-9_+-]{1,32}`), used as `:<id>:`. |
| `texture` | No | `<ns>:textures/gui/social/emotes/<id>.png` | Texture `ResourceLocation`. |
| `label` | No | Humanized `id` | Tooltip display name in the picker. |
| `category` | No | `"custom"` | Category tab (`faces`, `gestures`, `symbols`, `nature`, `activities`, `custom`, or any custom name). |
| `aliases` | No | `[]` | Extra shortcodes that resolve to this emote. |
| `unicode` | No | `[]` | Optional Unicode strings overridden by this custom image emote. |
| `frames` | No | `1` | Number of vertical animation frames (`1..64`) stacked top-to-bottom. |
| `frameTimeMs` | No | `120` | Duration of each animation frame in milliseconds (`20..5000`). |
| `scale` | No | `1.0` | Inline size multiplier (`0.75..1.5`). |

### 3. Local Config Folder (Quick Singleplayer / Testing)

Place `.png` files directly in:

```text
config/cobblemon_smartphone/emotes/<emote_id>.png
```

Optionally place a matching `<emote_id>.json` sidecar file next to the `.png` with `label`, `category`, `aliases`, `frames`, `frameTimeMs`, or `scale`.
