# HUD sleep overlay

Minecraft 26.3 calls `Hud.extractSleepOverlay` after the boss overlay
and opens a GUI stratum for a fullscreen translucent fill. Radiant
extracts that fill into `GUI before blur` with the legacy RGB tint
`#101020` and integer alpha. The fade rises to alpha 220 at tick 100
and falls to zero over the next ten ticks.

The comparison replays the OpenGL fill at its original HUD call site.
The Vulkan sleep stratum tints the world, hotbar, player stats and
boss overlay. While it is active, the experience and jump bars,
experience level and selected item name are drawn above the fill to
match legacy layering. The shared GUI pipeline disables depth for
the fill, and its blend state replaces destination alpha as OpenGL
does. Both backends follow the existing HUD gate, which allows the
overlay with an open screen when the HUD is hidden.

## Same-frame comparisons

Production `check.py` at `969878f8` matched 114/114 populated frames
across all four configurations (`run-_333dq98`). The production rebuild
after the fixtures matched 107/107 (`run-71z2tbr_`). Both runs reported
zero differing RGB pixels and zero Vulkan validation errors.

The Creative fixture matched 616/616 populated frames, including 457
with visible tint (`run-wpe1dijt`). It cycled timers 0, 1, 25, 50, 99,
100, 101, 105, 109 and 110 in every configuration. At timer 100 it also
tested a hidden HUD both with and without an open screen. The fixture
confirmed the legacy alpha byte and measured the tint against the
source-over RGB equation on the OpenGL reference. The equation differed
from OpenGL by at most one channel level due to blend rounding.
OpenGL and Vulkan matched each other exactly.

The Survival fixture matched 504/504 populated frames, including 392
with visible tint (`run-08a07ko5`). It used the same timer and
visibility cases with the experience bar, level and a partially faded
item name visible whenever the HUD rendered. Both fixtures reported
zero differing RGB pixels and zero Vulkan validation errors.

| Configuration | Creative exact | Creative visible | Survival exact | Survival visible |
| --- | ---: | ---: | ---: | ---: |
| Display lists | 154/154 | 114 | 119/119 | 91 |
| Display lists with render regions | 151/151 | 110 | 122/122 | 94 |
| VBOs | 161/161 | 121 | 132/132 | 104 |
| VBOs with render regions | 150/150 | 112 | 131/131 | 103 |

Both fixtures used the default assets with shader packs, antialiasing
and anisotropic filtering off. Run them from the repository root.

```sh
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/sleep-overlay.init.gradle --seconds 5
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/sleep-overlay-survival.init.gradle --seconds 4
```
