# KingdomNameTags — Premium Edition

Original, modular, fully configurable nametag, animation, below-name display, and inventory GUI plugin for **Minecraft Paper** servers (`1.21.5+`, Java 21+).

## Compatibility & Testing Transparency

- **Compile Target:** Paper API `1.21.5-R0.1-SNAPSHOT`, Java `21` (`pom.xml` includes an optional `-Pjava25` profile for future releases).
- **Architecture:** Uses Adventure `Component` / `MiniMessage`, Paper `Scoreboard` Teams, and `TextDisplay` passenger entities behind the `VersionAdapter` interface — avoiding brittle NMS packet internals.
- **Verification Note:** Because Java/Maven were not installed in the generation environment, `mvn clean package` and in-game server tests across Minecraft 1.21.5–26.4 were **not** executed here. Use the included GitHub Actions workflow (`.github/workflows/build.yml`) to compile `KingdomNameTags.jar`, then test on your target Paper server version before production rollout.

## Features

- **Nametag System:** Unlimited custom tags in `nametags.yml`, prefixes, suffixes, rank/permission/player/default scopes, priority selection, MiniMessage, RGB/HEX, gradients, custom fonts, tab-list mirroring, per-world overrides, sneak/invisibility hiding, and per-player visibility.
- **Three Render Modes:** `TEAM` (scoreboard only), `DISPLAY` (Paper `TextDisplay` multi-line floating tag), or `HYBRID` (recommended: scoreboard team sorting/tab + floating `TextDisplay`).
- **Below-Name Displays:** Independently enable/disable `HEALTH`, `KILLS`, `DEATHS`, `BALANCE`, `PING`, `LEVEL`, `EXPERIENCE`, `PLAYTIME`, `TEAM`, or `CUSTOM` PlaceholderAPI lines in `displays.yml`.
- **Animation Engine:** `FRAMES`, `GRADIENT_SHIFT`, `RAINBOW`, `WAVE`, `PULSE`, `TYPEWRITER`, `SCROLL`, and `BLINK` presets with per-animation speed and permission.
- **Configurable Inventory GUI:** 7 menus in `gui.yml` — Main, Nametags, Ranks, Animations, Preview, Player Settings, and Admin Management — with custom titles, sizes, materials, fallback materials, custom model data, lore, sounds, permissions, actions, fillers, and pagination buttons.
- **Commands & Tab Completion:** `/nametags`, `/nametag list|set|remove|preview|reload|give|clear|toggle|admin` with permission checks, configurable cooldowns, runtime extra aliases, and permission-filtered tab completion.
- **Optional Integrations:** Works standalone or with LuckPerms, PlaceholderAPI (registers `%kingdomnametags_*%`), and Vault Economy.
- **Storage Backends:** `YAML`, `SQLITE`, or `MYSQL` with async saving/loading and clean shutdown flushing.

## Installation

1. Build `KingdomNameTags.jar` via GitHub Actions (`.github/workflows/build.yml`) or locally:
   ```bash
   mvn -B clean package
   ```
   Output: `target/KingdomNameTags.jar`
2. Place `KingdomNameTags.jar` into your Paper server's `plugins/` directory.
3. Optional plugins: `LuckPerms`, `PlaceholderAPI`, `Vault` (with an economy provider).
4. Start or restart the server to generate all 11 configuration files in `plugins/KingdomNameTags/`.
5. Run `/nametag admin validate` to verify YAML configs after edits, or `/nametag reload` to apply changes live.

## Commands

| Command | Permission (default) | Description |
| --- | --- | --- |
| `/nametags` | `kingdomnametags.use` | Open the main GUI menu |
| `/nametag list` | `kingdomnametags.list` | List all nametags with priority & status |
| `/nametag set <id> [player]` | `kingdomnametags.set` / `.set.others` | Equip a nametag |
| `/nametag remove [player]` | `kingdomnametags.remove` / `.remove.others` | Clear active override |
| `/nametag preview [id]` | `kingdomnametags.preview` | Preview above head & action bar |
| `/nametag toggle [self\|others\|belowname]` | `kingdomnametags.toggle` | Toggle visibility |
| `/nametag give <player> <id>` | `kingdomnametags.give` | Unlock a nametag for a player |
| `/nametag clear <player>` | `kingdomnametags.clear` | Wipe all overrides/unlocks |
| `/nametag reload` | `kingdomnametags.reload` | Reload all 11 YAML files safely |
| `/nametag admin <gui\|debug\|validate\|info\|anim\|version>` | `kingdomnametags.admin` | Admin tools & diagnostics |

## PlaceholderAPI Expansion

When PlaceholderAPI is installed, KingdomNameTags registers:
- `%kingdomnametags_id%`
- `%kingdomnametags_display%`
- `%kingdomnametags_prefix%`
- `%kingdomnametags_suffix%`
- `%kingdomnametags_priority%`
- `%kingdomnametags_visible%`
