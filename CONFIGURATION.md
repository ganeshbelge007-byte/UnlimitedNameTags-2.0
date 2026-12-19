# Configuration Reference

All 11 configuration files live inside `plugins/KingdomNameTags/` after the first boot. Every key is validated by `/nametag admin validate`.

## File Overview

1. `config.yml` — Master toggles, render mode (`TEAM` / `DISPLAY` / `HYBRID`), height offset, view range, sneak/invisibility hiding, per-world overrides, command aliases & cooldowns, async autosave.
2. `messages.yml` — Prefix, command outputs, admin inspection lines, help list (MiniMessage + HEX + legacy `&`).
3. `gui.yml` — Full layouts for `main`, `nametags`, `ranks`, `animations`, `preview`, `settings`, and `admin` menus.
4. `permissions.yml` — Runtime mapping for every command, GUI, and wildcard permission node.
5. `sounds.yml` — Registry sound names, volume, pitch, and independent enable toggles.
6. `effects.yml` — Particle type, count, offsets, speed, and vertical spawn offset.
7. `database.yml` — Storage backend (`YAML`, `SQLITE`, or `MYSQL`) and connection settings.
8. `integrations.yml` — Optional LuckPerms, PlaceholderAPI, Vault, and scoreboard conflict settings.
9. `nametags.yml` — Unlimited nametag definitions (`DEFAULT`, `PERMISSION`, `RANK`, `PLAYER`).
10. `animations.yml` — Animation presets using `FRAMES`, `GRADIENT_SHIFT`, `RAINBOW`, `WAVE`, `PULSE`, `TYPEWRITER`, `SCROLL`, or `BLINK`.
11. `displays.yml` — Independent toggles and formats for all below-name lines and the scoreboard `BELOW_NAME` objective.

## MiniMessage Quick Tips

- Hex color: `<#10b981>Text</#10b981>`
- Gradient: `<gradient:#ef4444:#f59e0b><bold>OWNER</bold></gradient>`
- Rainbow: `<rainbow>LEGEND</rainbow>`
- Legacy codes (`&a`, `&#RRGGBB`) are automatically normalized before parsing.

## GUI Click Actions

Available inside `gui.yml` under `items.<id>.actions`:
- `OPEN_MAIN`, `OPEN_NAMETAGS`, `OPEN_RANKS`, `OPEN_ANIMATIONS`, `OPEN_PREVIEW`, `OPEN_SETTINGS`, `OPEN_ADMIN`
- `CLOSE`, `PREV_PAGE`, `NEXT_PAGE`
- `TOGGLE_OWN`, `TOGGLE_OTHERS`, `TOGGLE_BELOWNAME`, `CLEAR_NAMETAG`
- `ADMIN_RELOAD`, `ADMIN_VALIDATE`, `ADMIN_TOGGLE_DEBUG`
- `EQUIP:<nametag_id>`, `ANIM:<animation_id|NONE>`, `PREVIEW:<nametag_id>`
- `COMMAND:<player_cmd>`, `CONSOLE:<console_cmd>`
