# Changelog 0.9.7

## Combat
- Promoted the existing combat controller from the old Mob Focus Preview label to KillAura.
- Added independent player and mob target filters.
- Added persistent target-category settings.
- Excludes spectators, allies/friends and targets without line of sight.
- Attack selection now checks configured range and line of sight instead of requiring entity bounding boxes to overlap.
- Keeps the normal client attack-strength cooldown and configurable CPS cadence.
- Added ClickGUI controls for target categories, range, FOV, CPS, sort, rotation, smooth rotation, attack and multi-target mode.
- KillAura remains disabled in default module profiles.

## Visuals
- Registered Player ESP as a first-class Visuals module.
- Player ESP and Mob ESP can be toggled independently.
- Player outlines use a distinct color from mob outlines.
- ESP candidate list is sorted nearest-first before the 64-entity render cap.
- Both overlays require line of sight.
- Right-clicking a module card opens its settings; left-click still toggles it.

## Compatibility
- Preserves the old Mob Focus Preview / Combat Diagnostics toggle when loading legacy module settings.
- Retains the COMBAT_DIAGNOSTICS Java field as a deprecated alias for existing widgets.
- Bumped the client version to 0.9.7.

## Verification
- Source-level integration and API usage were reviewed against the repository's existing Minecraft 26.1.2 code.
- A Gradle build has not been executed in this environment.
