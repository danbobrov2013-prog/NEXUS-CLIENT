# NEXUS CLIENT 0.9.9

## Added
- Player ESP and Mob ESP: persisted Through Walls switch, effective only in an integrated singleplayer world.
- KillAura: integrated-singleplayer-only operation, Smart Crits timing and optional Auto Jump.
- ClickGUI controls for the new options on both compact and desktop layouts.
- JUnit 5 policy tests for render visibility and critical-hit timing.

## Safety and scope
- Multiplayer ESP continues to require line of sight, even when Through Walls is enabled in the config.
- KillAura does not select or attack targets in multiplayer.
- KillAura targeting still requires line of sight.
- No packet manipulation, anti-cheat bypass or server-specific profiles.
