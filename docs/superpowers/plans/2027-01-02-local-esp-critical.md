# NEXUS 0.9.9 — Local ESP and Critical Timing Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add integrated-singleplayer through-wall ESP and critical-hit timing with optional auto-jump, integrated into the existing NEXUS GUI and configuration.

**Architecture:** Keep the policies for visibility and critical timing as small pure Java helpers, then call them from the existing render/combat modules. Persist the new ESP and KillAura options through the current Properties files and expose them in existing settings pages.

**Tech Stack:** Java 25, Minecraft 26.1.2, Fabric, Mojang mappings, Gradle, JUnit 5.

**Spec:** `docs/superpowers/specs/2027-01-02-local-esp-critical-design.md`

## Global Constraints

- Minecraft 26.1.2 and Java 25.
- Through-wall ESP is effective only when `Minecraft.hasSingleplayerServer()` is true.
- KillAura target selection, rotation and attack logic run only in integrated singleplayer.
- KillAura target selection continues to require line of sight.
- No network packet, anti-cheat, public-server or server-profile behavior.
- Do not change SpiderModule, NoClipModule or AutoEatModule behavior.
- Preserve existing configuration keys and use defaults specified by the design.

## Review Focus

- Multiplayer with the through-wall option persisted as enabled must still require line of sight.
- A grounded player must not pass the critical-hit gate.
- A player rising after a jump must not pass the critical-hit gate before entering the falling phase.
- Water, climbing, passengers, elytra flight and sprinting must block the critical-hit gate.
- Auto-jump must not run without an eligible target, outside integrated singleplayer, or when the player cannot jump.

---

### Task 1: Pure visibility and critical-hit policies with tests

**Files:**
- Create: `src/main/java/dev/nexus/client/visual/EspVisibilityPolicy.java`
- Create: `src/main/java/dev/nexus/client/combat/CriticalHitGate.java`
- Create: `src/test/java/dev/nexus/client/visual/EspVisibilityPolicyTest.java`
- Create: `src/test/java/dev/nexus/client/combat/CriticalHitGateTest.java`
- Modify: `build.gradle`

**Interfaces:**
- Produces: `EspVisibilityPolicy.shouldRenderEntity(boolean, boolean, boolean)` and `CriticalHitGate.canCriticalHit(double, double, boolean, boolean, boolean, boolean, boolean, boolean)`; `CriticalHitGate.shouldStartJump(boolean, boolean, boolean, boolean, boolean, boolean, boolean)`.

- [ ] **Step 1: Add JUnit 5 test infrastructure and write failing tests first.**
- [ ] **Step 2: Run `gradle test` and confirm the new tests fail because the production policy classes do not yet exist.**
- [ ] **Step 3: Implement the pure policy helpers with the exact boolean gates described in the design.**
- [ ] **Step 4: Run `gradle test` and confirm all policy tests pass.**
- [ ] **Step 5: Commit the policy helpers and tests.**

### Task 2: Through-wall ESP and GUI

**Files:**
- Modify: `src/main/java/dev/nexus/client/visual/EspRenderer.java`
- Modify: `src/main/java/dev/nexus/client/gui/NexusScreen.java`

**Interfaces:**
- Consumes: `EspVisibilityPolicy.shouldRenderEntity(boolean, boolean, boolean)`.
- Produces: `EspRenderer.isThroughWalls()`, `EspRenderer.setThroughWalls(boolean)`.

- [ ] **Step 1: Add a failing policy integration test for the renderer's singleplayer/multiplayer decision, if the renderer predicate is extracted.**
- [ ] **Step 2: Implement persisted `throughWalls` setting and replace the unconditional line-of-sight filter with the pure policy call.**
- [ ] **Step 3: Add the Through Walls toggle to Player ESP and Mob ESP settings; show whether it is configured and whether it is currently local-world eligible.**
- [ ] **Step 4: Run `gradle build`; confirm all tests and compilation pass.**
- [ ] **Step 5: Commit ESP renderer and GUI changes.**

### Task 3: KillAura integrated-world gate and smart critical timing

**Files:**
- Modify: `src/main/java/dev/nexus/client/combat/KillAuraModule.java`
- Modify: `src/main/java/dev/nexus/client/gui/NexusScreen.java`

**Interfaces:**
- Consumes: `CriticalHitGate.canCriticalHit(...)` and `CriticalHitGate.shouldStartJump(...)`.
- Produces: `KillAuraModule.isSmartCrits()`, `setSmartCrits(boolean)`, `isAutoJumpForCriticals()`, `setAutoJumpForCriticals(boolean)`, and `isCriticalReady()`.

- [ ] **Step 1: Add tests covering grounded, rising, falling, excluded movement states, and auto-jump preconditions.**
- [ ] **Step 2: Gate KillAura's tick path on `mc.hasSingleplayerServer()`; do not remove target line-of-sight filtering.**
- [ ] **Step 3: Add critical-only timing and optional auto-jump, preserving the existing attack-strength cooldown and CPS cap.**
- [ ] **Step 4: Persist the two settings and expose them in both compact and desktop KillAura settings layouts.**
- [ ] **Step 5: Run `gradle build`; commit the combat and GUI changes.**

### Task 4: Version, changelog and final verification

**Files:**
- Modify: `gradle.properties`
- Modify: `src/main/java/dev/nexus/client/NexusClient.java`
- Modify: `README.md`
- Create: `CHANGELOG-0.9.9.md`

- [ ] **Step 1: Bump version values to 0.9.9 and document local-only scope.**
- [ ] **Step 2: Run the complete `gradle build` on the follow-up pull request and inspect the Actions result.**
- [ ] **Step 3: Inspect the final diff and open a PR targeting `main` without merging it.**
