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


## NEXUS Main Menu
- Replaces the vanilla title screen with a branded NEXUS entry screen.
- Native Singleplayer and Multiplayer screens are preserved.
- Direct entry to the NEXUS module GUI.
- Native Minecraft options screen and Quit Game action.
- Responsive centered layout with a dark technical grid and emerald accent palette.

## ClickGUI 2.0
- Seven navigation categories: Combat, Movement, Render, Player, World, HUD, Misc
- Compact two-column module grid
- Selected-module details panel with description and status
- Eight accent themes selectable from the bottom-right button
- Target HUD settings page with range, FOV, sorting, position, reset, editor, and save controls

## Existing diagnostics
- NEXUS Target HUD: health, distance, view angle, and display-only yaw/pitch diagnostics
- NEXUS HUD Editor: drag positioning, scale adjustment, preview, and settings persistence
- Combat Diagnostics: non-player entity selection and display-only angle preview

Combat Diagnostics and Target HUD are limited to local singleplayer entity diagnostics and exclude player entities. They do not attack entities, modify the player camera, or send interaction packets. Some module entries in the module library are configuration/UI placeholders and do not yet have a runtime implementation.

## Build
Use JDK 25 and Gradle 9.4 or newer:

```bash
gradle build
```

The JAR is written to `build/libs/`.
