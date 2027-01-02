# NEXUS CLIENT 0.9.3

## UX completion
- ClickGUI search stores the five most recent queries in `config/nexus-search.properties`.
- Category expansion/collapse state persists in `config/nexus-ui.properties`.
- Module cards display a star when enabled state differs from the module's default.
- Category reset requires a five-second chat confirmation: `/nexus confirm category`.
- Reset All requires `/nexus confirm reset` within five seconds.
- Active profile can be duplicated using a unique `_copy`, `_copy2`, ... suffix.
- Keybind conflicts are reported in chat and can be replaced with `/nexus replace <moduleId>` or cancelled with `/nexus cancel`.

## Runtime diagnostics
- Added optional `MemoryElement` using `RuntimeProbe.snapshot()`; disabled by default.
- Added `KeybindConflictHelper` and retained the reserved RSHIFT/RCONTROL/C bindings.

## Scope
- Existing ClickGUI screens, HUD elements, ESP renderer, combat diagnostic classes and keybindings are preserved.
- No automated attack, damage-bypass, X-Ray, hidden-entity reveal or free-camera functionality is added.
- Rendering remains native through `GuiGraphicsExtractor.fill/text`.
