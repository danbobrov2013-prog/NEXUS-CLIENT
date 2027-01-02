# NEXUS-CLIENT config examples

Copy the files you need into Minecraft's `config/` directory.

- `nexus-hud.properties` — HUD element enabled states, positions, scale and opacity.
- `nexus-item-counter.properties` — Item Counter tokens: `arrow`, `food`, `totem_of_undying`.
- `nexus-theme.properties` — selected palette and its color values.
- `nexus-client.properties` — client-wide settings.
- `nexus-profiles/default.json` — example JSON profile. Profiles are stored in `config/nexus-profiles/`; the active profile name belongs in `active.txt`.

The example profile contains an empty `configFiles` object. A profile created by the client also snapshots each `nexus-*.properties` file as Base64 in that object, while keeping module states, key codes, HUD values, theme and performance mode in readable JSON fields.

For the keystrokes widget, the example Y coordinate (713) is for a 873-pixel GUI height. Use HUD Editor after changing the display resolution.

## Version 0.9.1

- ESP view-cone culling with a 10-degree margin.
- Cached entity label widths, invalidated by GUI width/font changes.
- Performance mode suppresses tracer and filled-box passes.
- Sprint is listed under Movement and remains singleplayer-only.

- `nexus-esp.properties` — ESP display preferences for 0.9.1. The 10° view-cone margin is a renderer constant, not a runtime setting.
