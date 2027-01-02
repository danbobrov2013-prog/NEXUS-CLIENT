# NEXUS CLIENT

A client-side Fabric customization project for Minecraft Java 26.1.2.

## Stack
- Minecraft Java 26.1.2
- Fabric Loader 0.18.4
- Fabric API 0.155.5+26.1.2
- Fabric Loom 1.15.5
- Java 25
- Official Mojang mappings

## Controls
- Right Shift: open/close the NEXUS ClickGUI

## Current features
- Dark custom ClickGUI with NEXUS branding
- Visuals, HUD, Player and World categories
- Module registry and local ON/OFF state
- NEXUS Target HUD with health bar, distance, view angle, and display-only yaw/pitch diagnostics
- Target HUD settings: range, field of view, target sorting, HUD corner placement, and panel scale
- NEXUS HUD Editor with mouse drag positioning, live preview, scale controls, reset, and save
- Target HUD configuration saved in `config/nexus-target-hud.properties`
- Combat Diagnostics module: non-player entity selection, distance/FOV sorting, and display-only yaw/pitch preview
- GitHub Actions build workflow

Target HUD and Combat Diagnostics are limited to local singleplayer entity diagnostics and exclude player entities. They do not attack entities, modify the player camera, or send interaction packets.

## Build
Use JDK 25 and Gradle 9.4 or newer:

```bash
gradle build
```

The JAR is written to `build/libs/`.
