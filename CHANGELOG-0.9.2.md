# NEXUS CLIENT 0.9.2

## UX and infrastructure
- HUD Editor: 8 px snap-to-grid toggle, selected-element scaling (0.5–2.0), opacity control (0.2–1.0), per-element reset, and persistent selection highlight.
- HUD layout continues to persist in `config/nexus-hud.properties`.
- ConfigValidator scans `config/nexus-*.properties`, clamps recognized numeric values and records warnings in `config/nexus-config.log`.
- UpdateChecker reads optional `update_url` from `config/nexus-update.properties`, compares semantic versions and only posts a chat notice. It never downloads updates.
- CrashGuard writes guarded render failures and stack traces to `config/nexus-crash.log`.
- RuntimeProbe exposes FPS, active HUD count and used heap memory.
- Profile import validates JSON structure and base64 config payloads before writing a profile; invalid imports leave the active configuration untouched.
- ProfileManager supports duplicating an existing profile.
- Active profile is automatically saved every 60 seconds while a world is loaded.

## Compatibility
- Preserved existing ClickGUI, keybind manager, RSHIFT ClickGUI binding, RCONTROL HUD Editor binding, and current combat diagnostic classes.
- Native Minecraft rendering continues to use `GuiGraphicsExtractor.fill/text`; no ImGui backend or third-party dependency was added.

## Not included in this build
Automatic attacks/click automation, attack-trigger logic, critical-hit manipulation, knockback/fall-damage bypass, X-Ray/hidden-block reveal, entity glow through walls, and projectile targeting are not part of this release.
