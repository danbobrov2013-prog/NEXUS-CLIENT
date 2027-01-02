# Changelog 0.9.8

## Movement
- Reworked Spider with Smooth, Pulse and Step climb modes.
- Added adaptive mode, climb-speed control, pulse interval and fall-distance reset.
- Reworked NoClip into a local flight-style collision test using WASD, Space and Shift.
- Added configurable horizontal flight speed and vertical boost.
- Both movement modules are hard-gated to integrated singleplayer worlds.
- Removed movement-mode selection based on multiplayer server names.
- NoClip captures and restores the previous `noPhysics` state when disabled, when a screen opens, on player replacement, and on disconnect.
- Spider and NoClip settings persist to their own config files.

## Player utility
- Registered the existing Auto Eat module as a Player-category module.
- Added configurable hunger threshold, hotbar-only food selection and restoration of the previous selected slot.
- Auto Eat is restricted to integrated singleplayer worlds and does not take over manually active item use.

## UI
- Rebuilt the main menu as a responsive two-column dashboard with larger launch cards.
- Added live FPS, active-module and ping status cards.
- Added the NOVA violet/cyan theme as the first-run default; existing saved themes are preserved.
- Kept compact touch layouts and native Minecraft button hitboxes.
- Added Auto Eat settings to ClickGUI.
- Added detailed movement status and tuning screens.

## Version
- Bumped project version to 0.9.8.

## Verification
- GitHub Actions is configured to build with JDK 25 and Gradle 9.4.
- Final build status is reported separately from source changes.
