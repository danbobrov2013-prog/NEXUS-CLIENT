# NEXUS CLIENT

A client-side Fabric customization project for Minecraft Java 26.1.2.

## Stack
- Minecraft Java 26.1.2
- Fabric Loader 0.18.4
- Fabric API 0.155.5+26.1.2
- Fabric Loom 1.15.0
- Java 25
- Official Mojang mappings

## Controls
- Right Shift: open/close the NEXUS ClickGUI

## Current features
- Dark custom ClickGUI with NEXUS branding
- Visuals, HUD, Player and World categories
- Module registry and local ON/OFF state
- Target Inspector HUD for local singleplayer entity diagnostics
- Combat Diagnostics module: non-player entity selection, distance/FOV sorting, and display-only yaw/pitch preview
- GitHub Actions build workflow

Combat Diagnostics does not attack entities or modify the player camera. It is restricted to local singleplayer worlds and excludes player entities.

## Build
Use JDK 25 and Gradle 9.4 or newer:

```bash
gradle build
```

The JAR is written to `build/libs/`.
