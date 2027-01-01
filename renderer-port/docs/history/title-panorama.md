# Vulkan title panorama

**Current state.** At `790ce067` the title panorama matched pixel for pixel in all four configurations: fixed-phase,
animated, window-only, live-resize and cold-start comparisons, with zero Vulkan validation errors. The splash glyph
difference is fixed (`ee575fac`). Open: earlier intermittent title differences, including a 433-pixel one, did not recur
and their cause is unidentified.

Run IDs, measurements and full commands are in [the run record](archive/title-panorama-runs.md). Initial projection probes are in
[the early comparisons](archive/title-panorama.md). The texture-based predecessor is in
[worldless title screen](worldless-title-screen.md).

## How it works

Minecraft 26.3's `Panorama` extracts animation into GUI render state, which `GuiRenderer` consumes before the overlay and
GUI. `CubeMap` submits indexed cube faces. Radiant follows that order with its legacy face textures, poses, projection
and byte opacity per jittered sample. Faces keep separate texture bindings for their sampling state. Vulkan draws to a
256 × 256 target, copies it before each group of rotated blur taps, and the GUI samples the final copy with the rotated
crop. OpenGL still presents the game.

## Viewport and snapshot orientation

- The cube uses a negative Vulkan viewport anchored at the framebuffer height, matching OpenGL's interpolation
  precision (`0af0a978`).
- Each snapshot copy reverses framebuffer rows with a nearest blit (`2315fda8`).
- The affine GUI vertex transform rounds both products and adds them before the translation (`ee575fac`).

## Cubemap alpha and the final crop

Vulkan clears the cubemap with the default framebuffer's clear color and writes RGBA for the first jitter sample only.
Later samples and blur taps write RGB. The crop applies the active OpenGL alpha-test reference over the retained main
target. A fresh target starts from the main framebuffer's last clear color. Splash and loading draws use a separate
color target (`790ce067`). The [diagnosis](archive/title-panorama.md#alpha-and-crop-diagnosis-before-the-fix) has the
background.

## Live resize

Targets are recreated when the surface extent changes. All 48 title and 48 loading presentations matched, including the
first frames after each resize. Fixture: `live-resize`, checked with `verify-live-resize.py`.

## Animated window comparison

Window-only readbacks matched all 4,096 title frames at 743 × 481 and 744 × 482. Fixture: `title-window-sweep`.

## Cold-start window comparison

All 64 fresh launches matched with one comparison each. Script: `title-cold-start.py`.

## Reproduction

Fixtures are in `renderer-port/local/parity/fixtures/`. The usual run is
`python renderer-port/tools/terrain_parity.py run --init-script <fixture>.init.gradle --seconds 2` with
`title-panorama-viewport`, `title-panorama-viewport-sweep` (`--mode list`) or `title-splash-parity`. The window crop and
alpha fixtures need environment variables listed in the run record.
