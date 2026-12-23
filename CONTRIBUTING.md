# Contributing

How the code is organized and how to add to it. For players and server owners, see the [README](README.md).

## Setup

You need Java 21. The Gradle wrapper downloads everything else.

| Command | What it does |
|---|---|
| `./gradlew build` | Builds both loaders and runs the tests |
| `./gradlew test` | Runs only the tests |
| `./gradlew :fabric:runClient` | Starts the game on Fabric |
| `./gradlew :neoforge:runClient` | Starts the game on NeoForge |
| `./gradlew :fabric:runMultiplayer` | Starts a server and two clients, to test multiplayer |

The jars go to `fabric/build/libs` and `neoforge/build/libs`.

Before opening a pull request, run `./gradlew build` and check the change in game on both loaders. New texts need an entry in `en_us.json`; `scripts/compare_lang.py` lists what is missing in the other languages.

## Project Structure

```
├── common/           # Shared code (Kotlin + Java mixins) and all assets and data
│   └── src/main/kotlin/com/nbp/cobblemon_smartphone/
│       ├── actions/          # Built-in apps
│       ├── api/              # Public API (SmartphoneAction, storage links, datapack actions, registries)
│       ├── calendar/         # Calendar events and storage
│       ├── client/           # Screens, HUD, keybinds, rendering, smartwatch wheel
│       ├── command/          # /social and /smartphone commands
│       ├── compat/           # Optional mods that work the same on both loaders
│       ├── config/           # JSON config
│       ├── energy/           # Battery and charging
│       ├── gps/, structure/  # Biome and structure searches
│       ├── item/             # Smartphone, smartwatch, SD Card, battery and Rotom items
│       ├── network/          # Packets and handlers (packet/ and handler/)
│       ├── registry/         # Items, sounds and recipe serializers
│       ├── rotom/, server/   # Rotom radar, scanner and drone, smartwatch server state
│       ├── skin/, theme/     # 3D skins and themes
│       ├── social/           # Posts, messages, profiles, photos and calls
│       ├── tmcloud/          # TM Cloud and TM Machine
│       ├── ui/datapack/      # Custom screens defined in JSON
│       ├── upgrade/          # Upgrade registry, helpers and SimulatedItemUse
│       └── util/             # Player preferences, helpers
├── fabric/           # Fabric: init, networking, reload listeners, Trinkets, Accessories, energy
├── neoforge/         # NeoForge: init, networking, keybinds, Curios, Accessories, AE2, energy
├── scripts/          # Asset and translation scripts
├── studio/           # Cobblemon Smartphone Studio (web)
└── wiki/             # Documentation, synced with GitBook
```

Everything that doesn't depend on the loader lives in `common/`. The `fabric/` and `neoforge/` modules only have what each loader needs:

| Concern | Location |
|---|---|
| Apps, upgrades, recipes, packets, screens | `common/` |
| Item registration | `common/registry/` via `RegistryProvider` |
| Loader events | `fabric/`, `neoforge/` |
| Accessory slots and energy | `fabric/compat/`, `neoforge/compat/`, `neoforge/energy/` |
| Mixins | `common/src/main/java/.../mixin/` |

## Core Patterns

### Registries

```
SmartphoneActionRegistry         apps shown on the home screen
SmartphoneUpgradeRegistry        known upgrades (NBT key and metadata)
SmartphoneStorageLinkRegistry    storage mods linked with sneak + right-click
CobblemonSmartphoneItems         items (extends RegistryProvider)
```

```kotlin
// Registration (in CobblemonSmartphone.init)
SmartphoneUpgradeRegistry.register(
    SmartphoneUpgrade(id = "upgrade_pokenav", nbtKey = "upgrade_pokenav", ...)
)

// Use
smartphone.hasUpgrade("upgrade_pokenav")
```

### Loader-Specific Code

Common code can't reference Trinkets or Curios, so each loader sets a function on startup:

```
common/util/SmartphoneHelper.kt           getSmartphoneImpl: ((Player) -> ItemStack?)?
fabric/CobblemonSmartphoneFabric.kt       SmartphoneHelper.getSmartphoneImpl = { SmartphoneCompatManager.getSmartphone(it) }
neoforge/CobblemonSmartphoneNeoForge.kt   SmartphoneHelper.getSmartphoneImpl = { SmartphoneCompatManager.getSmartphone(it) }
```

Always find the phone with `SmartphoneHelper.getSmartphone(player)`. It falls back to the inventory.

The rest of the startup goes through the `Implementation` interface, which each loader implements:

```kotlin
interface Implementation {
    val networkManager: NetworkManager
    fun registerItems()
    fun registerRecipeSerializers()
    fun registerSounds()
    fun registerCommands()
    fun registerReloadListeners()
}
```

To check if an optional mod is present, use `isModLoaded(modId)` from `ModChecker.kt`.

### Apps

An app is a `SmartphoneAction`:

```kotlin
interface SmartphoneAction {
    val id: String
    val texture: ResourceLocation
    val hoverTexture: ResourceLocation
    val glyph: ResourceLocation?          // Optional mask tinted with the theme colors
    val displayName: Component
    fun onClick()                         // Client-side
    fun isEnabled(): Boolean = true       // Client-side visibility check
    fun badgeCount(): Int = 0             // Notification badge, read every frame
}
```

`SmartphoneActionRegistry.getEnabledActions()` keeps only the apps whose `isEnabled()` is true. That is how apps locked by an upgrade, a missing mod or the config stay hidden. The server must check the same conditions again in the packet handler.

### Network Packets

```
network/packet/                   CobblemonSmartphoneNetworkPacket<T>, with sendToServer() and sendToPlayer()
network/handler/                  ServerNetworkPacketHandler<T> and client handlers
CobblemonSmartphoneNetwork.kt     c2sPayloads and s2cPayloads lists
```

Built-in apps have their own packets. Datapack apps share `ExecuteDatapackActionPacket`, which carries the action ID.

## Upgrades

Installed upgrades are boolean flags on the smartphone:

```
minecraft:custom_data
  └── cobblemon_smartphone:upgrades
        ├── upgrade_pokenav: 1b
        └── upgrade_waystone: 1b
```

**SD Cards and batteries** are how the built-in upgrades work. A shapeless recipe creates a `cobblemon_smartphone:sd_card` with the upgrade key in `cobblemon_smartphone:sd_card_upgrade`. The App Store sends `InstallUpgradePacket`, and `InstallUpgradeHandler` checks the item, consumes it and adds the flag. Batteries follow the same path from the settings screen.

**Smithing recipes** also work, for datapacks. They use vanilla `minecraft:smithing_transform` with the `cobblemon_smartphone:smartphones` tag as the base. `MixinSmithingTransformRecipe` copies the base phone, which keeps its color and data, and adds the upgrades, energy capacity or skin written in the recipe result. One recipe covers the 16 colors. See the [recipe format](wiki/README.md#upgrade-smithing-recipe-format).

`SimulatedItemUse.simulate(player, itemPredicate, useAction)` lets an app "use" an item from an optional mod without referencing its classes. It puts a temporary stack in the main hand, runs the action and always restores the original item.

Recipes that need another mod have a condition for each loader. Both can stay in the same file:

```json
{
  "fabric:load_conditions": [{ "condition": "fabric:all_mods_loaded", "values": ["cobblenav"] }],
  "neoforge:conditions": [{ "type": "neoforge:mod_loaded", "modid": "cobblenav" }]
}
```

## Datapack Content

| Content | Folder | Loader |
|---|---|---|
| Apps | `data/<namespace>/smartphone_actions/` | `DatapackActionLoader` |
| Screens | `data/<namespace>/smartphone_screens/` | `DatapackScreenLoader` |
| Skins | `data/<namespace>/smartphone_skins/` | `DatapackSkinLoader` |

The loaders run on every `/reload`. Fabric needs a small wrapper for each one (`Datapack*ReloadListenerWrapper`), and NeoForge registers them in `AddReloadListenerEvent`. The server then sends the result to the clients with the matching sync packet. The formats are documented in the [wiki](wiki/README.md).

## Config

`SmartphoneConfig.kt` reads `config/cobblemon_smartphone.json` and writes it back with any missing option. The sections are `ignoreUpgrades`, `cooldowns`, `features`, `pokeInfo`, `gps`, `structureCompass`, `social`, `calendar`, `energy` and `rotom`.

To add an option, add a field with a default value to the right section. If the client needs the server's value, send it when the player joins, as `SyncRotomConfigPacket` does.

## Mixins

Declared in `common/src/main/resources/cobblemonsmartphone.mixins.json`.

| Mixin | Purpose |
|---|---|
| `EntityMixin` | Saves player preferences |
| `MixinSmithingTransformRecipe` | Keeps the phone's color and data in smithing recipes |
| `MixinStartScanningHandler`, `MixinFinishScanningHandler`, `MixinPokedexUsageContext`, `MixinPlayerExtensionsKt` | Pokédex scanner through the smartphone |
| `ModelLoaderMixin`, `ItemRendererMixin`, `MixinItemInHandRenderer`, `ItemInHandLayerMixin` | Item models, skins and hands |
| `PlayerRendererMixin`, `HumanoidModelMixin` | Rotom, smartwatch and arm poses on the player |
| `CameraMixin`, `ClientEntityTurnMixin`, `KeyboardInputMixin`, `MinecraftClientMixin` | Rotom Drone and selfie camera, and wheel clicks |
| `GameRendererMixin` | Camera zoom |
| `LevelRendererMixin`, `ScreenRenderMixin`, `GuiGraphicsMixin`, `GuiMixin` | World and screen overlays, notification badges, crosshair |
| `KeyboardHandlerMixin`, `MouseHandlerMixin`, `InventoryMixin` | Input for overlays, notifications, drone, camera and smartwatch wheel |
| `BossHealthOverlayAccessor`, `ToastComponentAccessor` | Space already taken at the top of the screen, so notifications go below it |

Mixins for other mods have their own config file:

| Mixin | Config | Purpose |
|---|---|---|
| `CobblenavItemCheckMixin` | `cobblemonsmartphone-cobblenav.mixins.json` | Lets CobbleNav accept a smartphone with the upgrade in place of its item |
| `PlayerSlotRescueMixin` (Fabric) | `cobblemonsmartphone-accessories.mixins.json` | Saves the items from the duplicated slots of older versions |
| `MixinStorageTerminalBlockEntity` | `cobblemonsmartphone-tomsstorage.mixins.json` | Keeps a Tom's Storage terminal open when the phone opens it from afar |

The Trinkets slots are in `fabric/src/main/resources/trinkets_slots/`. `pack.mcmeta` turns them off when the Trinkets layer of Accessories is installed, because Accessories already has its own slots.

## Adding a Built-in App

1. Create the action in `actions/`, implementing `SmartphoneAction`.
2. If it needs the server, create the packet in `network/packet/` and the handler in `network/handler/`, and register them in `CobblemonSmartphoneNetwork.kt`.
3. Register the action in `CobblemonSmartphone.registerDefaultActions()`.
4. Add an option in `SmartphoneConfig.Features` and check it in both `isEnabled()` and the handler.
5. Add the texts to `en_us.json` and the icon textures.

## Adding an Upgrade

1. Register a `SmartphoneUpgrade` in `CobblemonSmartphone.registerDefaultUpgrades()`, with the app it unlocks in `actionId`.
2. Create the `sd_card_<name>.json` recipe in `common/src/main/resources/data/cobblemon_smartphone/recipe/`, with load conditions if it needs another mod.
3. Check the upgrade in the app's `isEnabled()` and in its handler.
4. Add the texts to `en_us.json`.

## Dependencies

Exact versions are in `gradle.properties`.

| Dependency | Minimum | Notes |
|---|---|---|
| Cobblemon | 1.8.0 | Required |
| Fabric Loader, Fabric API, Fabric Language Kotlin | Loader 0.16.5 | Required on Fabric |
| NeoForge, Kotlin for Forge | 21.1, 5.5 | Required on NeoForge |
| Trinkets | 3.10.0 | Optional, Fabric |
| Curios | 9.0.0 | Optional, NeoForge |
| Accessories | | Optional, both loaders |
| Simple Voice Chat, JEI, Controlify | | Optional, compiled against their API and never bundled |

Architectury is only used at build time. Players don't need Architectury API.

Optional mods can't be required to start the game. Keep their classes inside `compat/` and only touch them after checking that the mod is loaded.

## Studio

```bash
cd studio
pnpm install
pnpm dev
```

Requires Node 20 or newer and pnpm.
