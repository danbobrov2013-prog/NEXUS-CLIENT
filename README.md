# NEXUS CLIENT

A client-side Fabric utility client for Minecraft Java 26.1.2.

## Stack
- Minecraft Java 26.1.2
- Fabric Loader 0.18.4
- Fabric API 0.155.5+26.1.2
- Fabric Loom 1.15.5
- Java 25
- Official Mojang mappings

## Controls
- Right Shift: open the in-game NEXUS ClickGUI

## NEXUS Main Menu
- Responsive two-column launch dashboard with a dedicated brand rail, animated cards and live FPS/module/ping status.
- NOVA is the first-run violet/cyan theme; DARK, LIGHT, NEON and MATRIX remain available.
- Uses Minecraft's native world selection, server list and options screens.

## ClickGUI 0.6
- Rounded panels and module cards, green accent states, and a short fade-in animation.
- Responsive layout for narrow GUI sizes and touch-sized buttons.
- Native Screen buttons preserve normal mouse/touch activation.
- Eight accent themes and enabled-only filter.
- Dedicated KillAura, Player/Mob ESP, Auto Eat and Target HUD settings pages.
- Compact top-tab layout and paging for narrow/touch screens.
- Staggered fade/slide transitions, hover glow and animated module switches.
- Responsive three-area layout: category navigation, module cards, and a details panel.
- Module cards toggle immediately on the first tap or mouse click.
- Native Minecraft button hitboxes are retained for mouse/touch input.
- Enabled module states are saved to `config/nexus-modules.properties`.

## Functional HUD widgets
- FPS Counter
- Coordinates
- Movement Stats (blocks per second)
- World Info (dimension and in-game clock)
- Keystrokes (WASD and jump)
- Direction and yaw
- Ping Display when connected to a server
- Armor Status (aggregate durability)
- Potion Effects (effect level and remaining time)
- Session Timer
- Target HUD for non-player entities in local singleplayer

## Cosmetic visuals
- ChinaHat draws a configurable cone above selected players with Fabric 26.1 level-render events.
- Radius, height, ARGB color, outline and self/other visibility are configurable.
- Settings persist in `config/nexus-chinahat.properties`; swimming, elytra flight and crouching players are skipped.

## Mob visuals
- Mob ESP and Player ESP draw screen-space boxes, labels, health bars and tracers for visible entities.
- Shared Entity ESP settings: range, boxes, filled boxes, names, health bars, tracers and color.
- Mob Radar settings: range, radius/size and distance labels.
- Quick profiles: Balanced, Performance and Visuals.
- Hitbox Viewer draws projected outlines of visible non-player entities in local singleplayer.
- Mob Radar displays a circular, heading-relative map of visible non-player mobs.
- Player ESP and Mob ESP are independent; both require line of sight and never reveal entities through walls.

## Movement utilities
- Spider has Smooth, Pulse and Step climb styles, adaptive mode, climb-speed tuning, pulse interval and fall-distance reset.
- NoClip uses WASD for horizontal movement, Space to ascend and Shift to descend; flight speed and vertical boost are configurable.
- Both movement tools are hard-gated to integrated singleplayer worlds. They do not inspect multiplayer server names or anti-cheat profiles.
- NoClip restores the original player collision flag on disable, screen open, world change and disconnect.
- Settings persist in `config/nexus-spider.properties` and `config/nexus-noclip.properties`.

## Player utilities
- Auto Eat consumes food from hotbar slots only when hunger falls below the configured threshold.
- The previous hotbar slot is restored after eating; settings persist in `config/nexus-auto-eat.properties`.
- Auto Eat runs only in integrated singleplayer worlds.

## UI polish
- Shared rounded drawing primitives, animated transitions and responsive touch targets.
- NOVA dashboard theme with violet/cyan accents, status cards and two-line launch tiles.
- Right-clicking a module card opens its settings; left-click toggles the module.

## KillAura
- Selects living player and mob entities with configurable range, FOV and priority (distance, health or angle).
- Independent player/mob target switches; spectators, allies/friends and entities without line of sight are ignored.
- Rotation supports smooth interpolation with a configurable rotation speed.
- Attack cadence is configurable; vanilla client attack cooldown and the configured range/line-of-sight checks are retained.
- Optional multi-target rotation/selection and live target diagnostics.
- Settings persist to `config/nexus-killaura.properties`.
- KillAura is disabled by default and must be explicitly enabled from ClickGUI.

## Entity ESP
- Player ESP and Mob ESP are separate module switches.
- Player outlines use a distinct accent color; mob outlines use the selected theme color.
- Candidate entities are sorted nearest-first before the 64-entity render cap.
- The overlay requires line of sight; it does not render through blocks.
- Right-click a module card to open its settings. Left-click toggles the module.

## XRay compatibility
The unsupported XRay renderer hook has been removed. The compatibility controller remains inert and does not filter block rendering.

## Build
Use JDK 25 and Gradle 9.4 or newer:

```bash
gradle build
```

The JAR is written to `build/libs/`.

## Native EspRenderer
- Minecraft 26.1.2 HUD rendering using `GuiGraphicsExtractor.fill(...)` and `text(...)`.
- Registered using Fabric `HudElementRegistry.addLast`.
- Public API: `render(GuiGraphicsExtractor gfx, Minecraft mc, float range, Predicate<LivingEntity> filter)`.
- Features: outline box, filled box, name, health bar, tracer, distance.
- Supports `setColor(int argb)` and `setMaxDistance(float)`.
- Retains existing Mob ESP settings in `config/nexus-mob-esp.properties`.
- Visible player and mob entities are supported; line of sight is required.
- No ImGui binding, ImGui backend, GLFW dependency or direct OpenGL calls.
- Examples are in `EspRendererExamples`, using `Mob.class::isInstance` and `LivingEntity.class::isInstance`.

## Управление в FCL (Android)
- Tap по карточке модуля: включить или выключить.
- Long-press 300 ms: открыть настройки выбранного модуля.
- Перетаскивание элемента в HUD Editor: изменить его положение; привязка к сетке 16 px включается кнопкой SNAP 16.
- RSHIFT: открыть ClickGUI.
- RCONTROL: открыть HUD Editor.
- Кнопки редактора рассчитаны на touch-ввод, высота кнопок — 32 px.

## Управление в FCL (Android) — 0.9.3
- Tap по карточке: переключить модуль; long-press 300 ms: настройки.
- Поиск: тап по строке открывает последние 5 запросов; Enter сохраняет текущий запрос.
- Категории: заголовок-стрелка сворачивает/разворачивает список; свайп по панели категорий переключает категории.
- RSHIFT: ClickGUI; RCONTROL: HUD Editor; C: Zoom.
- Подтверждение Reset All: `/nexus confirm reset` в течение 5 секунд после запроса.
- Подтверждение Reset Category: `/nexus confirm category` в течение 5 секунд.
- Замена конфликтующего бинда: `/nexus replace <moduleId>`; отмена: `/nexus cancel`.
- Кнопки ClickGUI и HUD Editor имеют высоту не менее 28 px.


## 0.9.5
- ChinaHat cosmetic renderer and persistent appearance settings.
- Module toggles display native two-second HUD toast notifications.
- ClickGUI category glyphs, hover feedback, movable window and soft shadow.
- HUD Editor includes a 16 px snap-to-grid toggle.
- RSHIFT and RCONTROL remain unchanged.


## NEXUS 0.9.9 follow-up

- Player ESP and Mob ESP have a persisted **Through Walls** option. It is effective only in an integrated singleplayer world; multiplayer continues to require line of sight.
- KillAura is restricted to integrated singleplayer. Its **Smart Crits** option waits for a valid falling critical-hit window; optional **Auto Jump** starts a local jump when a valid target is selected.
- KillAura target selection still requires line of sight. No multiplayer attack automation or anti-cheat/network behavior is included.
