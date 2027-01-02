# NEXUS-CLIENT 0.9.1

## Included
- Conservative view-cone culling before full AABB projection.
- Cached text widths for repeated ESP labels; cache clears on GUI-width or font changes.
- Performance mode suppresses tracer and filled-box rendering.
- ESP filters, box geometry, names, health bars and distance semantics remain unchanged.
- Updated project version to 0.9.1.
- Sprint convenience toggle is categorized under Movement and remains restricted to a local singleplayer world; the new `AutoSprintModule` facade delegates to the existing implementation.

## Not included in this build
Combat automation, automatic target attacks, damage/knockback bypasses, X-Ray, free-camera, and hidden-player or through-wall reveal features are not part of this implementation.

## Rendering notes
- `GuiGraphicsExtractor` has no public rectangle batch API in the current project target, so outlined boxes retain the minimal four-fill implementation.
