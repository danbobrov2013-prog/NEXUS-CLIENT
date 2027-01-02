# NEXUS 0.9.9 — Local ESP and Critical Timing Design

Date: 2027-01-02

## Intent

Improve the existing visual and combat modules for isolated, integrated-singleplayer test worlds. The immediate user priorities are through-wall ESP and smarter critical-hit timing in KillAura.

## Goals

- Add a persisted `THROUGH WALLS` ESP option shared by Player ESP and Mob ESP.
- Permit that option to bypass line-of-sight filtering only when `Minecraft.hasSingleplayerServer()` is true.
- Preserve normal line-of-sight filtering in multiplayer.
- Restrict all KillAura targeting, rotation and attack operations to an integrated singleplayer world.
- Add a `SMART CRITS` option that waits for a valid falling critical-hit window.
- Add optional `AUTO JUMP` that initiates a jump when a valid target exists and the player is grounded, then lets the player fall into the critical window.
- Persist options, expose them in the existing right-click settings pages, and bump the mod version to 0.9.9.

## Non-goals

- No multiplayer attack automation, wall targeting, packet manipulation, anti-cheat bypass or server-specific logic.
- No change to KillAura's existing line-of-sight target selection.
- No new rendering dependency or external runtime library.

## Approaches

1. Remove line-of-sight checks globally. Rejected: it would enable through-wall entity discovery outside the local test world.
2. Make through-wall rendering a global option. Rejected: a UI preference alone is not a security boundary.
3. Gate through-wall rendering with the integrated-server state and hard-gate KillAura to integrated singleplayer. Chosen: it matches the project's existing Spider/NoClip/Auto Eat boundary and preserves visible-only ESP in multiplayer.

## Behavior and interfaces

- `EspVisibilityPolicy.shouldRenderEntity(boolean throughWalls, boolean integratedSingleplayer, boolean hasLineOfSight)` centralizes the render predicate.
- `CriticalHitGate.canCriticalHit(...)` checks positive fall distance, downward movement, and the vanilla-compatible exclusion conditions.
- `CriticalHitGate.shouldStartJump(...)` guards the optional local auto-jump.
- `EspRenderer` persists `throughWalls` in `config/nexus-esp.properties`; missing properties default to enabled for the requested local-world behavior.
- `KillAuraModule` persists `smartCrits` and `autoJumpForCriticals` in `config/nexus-killaura.properties`; both default to false for backward-compatible combat timing.
- Existing module settings UI exposes the new controls. Right-click module settings behavior remains unchanged.

## Constraints

- Minecraft 26.1.2, Java 25, Fabric, Mojang mappings.
- Existing branch `feature/killaura-player-esp-ui` remains untouched; implementation is isolated in a follow-up branch.
- No changes to SpiderModule, NoClipModule or AutoEatModule behavior.
- Preserve prior config keys and defaults.
- The main branch is not modified or merged automatically.

## Verification

- Unit-test the pure ESP visibility and critical-window policies.
- Run the repository's `gradle build` workflow, including tests, on the follow-up PR.
- Report runtime gameplay testing separately; CI compilation is not a substitute for an in-game test.
