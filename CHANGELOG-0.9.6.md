# NEXUS CLIENT 0.9.6

## Local movement test modules
- Added Spider wall-climb test for integrated singleplayer worlds.
- Added NoClip collision test for integrated singleplayer worlds.
- Added automatic local-world profile detection and persistent settings.
- Added ClickGUI controls for climb speed, horizontal speed cap, vertical boost, and fall-distance reset.
- NoClip restores the player's previous noPhysics value when disabled, on disconnect, or outside singleplayer.
- Multiplayer sessions always resolve the movement profile to Off; the code does not inspect server names or addresses.

## Rendering compatibility
- Replaced inaccessible RenderType factory calls in ChinaHat with public RenderPipeline and RenderSetup APIs.
- Changed cone geometry to triangle-fan topology.
