# NEXUS CLIENT

A client-side Fabric customization project for Minecraft Java 26.1.2.

## Stack
- Minecraft Java 26.1.2
- Fabric Loader 0.18.4
- Fabric API 0.155.5+26.1.2
- Fabric Loom 1.15.0
- Java 25

## Controls
- Right Shift: open/close the NEXUS ClickGUI

## Current features
- Dark custom ClickGUI with NEXUS branding
- Visuals, HUD, Player and World categories
- Module registry and local ON/OFF state
- GitHub Actions build workflow

The initial modules are safe client-side display/debug toggles. Visual diagnostics are intended for worlds you control.

## Build
Use JDK 25 and Gradle 9.4 or newer:

```bash
gradle build
```

The JAR is written to `build/libs/`.
