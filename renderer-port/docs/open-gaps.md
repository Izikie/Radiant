# Open parity gaps

Earlier measurements and the list of matched screens are in [the run record](history/archive/open-gaps-runs.md).

## Reproducible

| Pass | Difference | Details |
| --- | --- | --- |
| Fixed front F5 sword replay | Blue 171 vs. 172 at (375, 196). The first glint layer differed by one float step in interpolated U across a filter rounding threshold. | [world sweep](history/world-rendering-sweep.md#fixed-front-f5-sword-replay) |

## Seen, not reproduced or not explained

| Where | Difference |
| --- | --- |
| Gizmo run `run-ya2jtmgu`, sample 72 | 3,976 tutorial toast background pixels: OpenGL black, Vulkan (33, 33, 33) |
| Slab baseline `run-ej246t6z` | One VBO outline pixel; seven one-level green pixels in display-list regions. Gone in the [corrected run](history/block-selection-outline.md#slab-warmup-coverage) |
| [Live player rerun](history/world-rendering-sweep.md#local-and-remote-players) (211/224) | One enchanted-sword pixel off by one channel level in each of 13 frames. The plain-sword control had one front F5 frame with one-level blue differences on 41 player model pixels. The original rear F5 sleeve had 32 pixels off by one green level. The nearest-filter glint control had one sword pixel off by 14 blue levels. |
| World passes | Earlier intermittent differences, listed in the [world sweep](history/world-rendering-sweep.md) |
| Hotbar decoration | One VBO frame, one level above the hotbar |
| Selected item name | One VBO regions frame, one-level green on 37 hand pixels |
| Tab icons, hotbar regression | One display-list regions frame, one-level green on 717 hand pixels |
| Short-window overlay message | Three one-pixel differences outside the message |
| HUD title, title inactive | One display-list world pixel |
| Hidden-window check `run-l50ufewf` | One VBO frame, one-level red on 156 lower-right pixels. Rerun exact |
| Delete World check `run-qwvvzuxc` | One VBO regions gallery frame, one-level green on 277 pixels. Rerun exact |
| Slot fixture, mouse-following preview | Two player preview pixels, display-list regions |
| Tab and destroy-slot tooltips | One preview pixel, four-level green, display-list regions |
| Survival inventory background | Three single pixels in the player preview, one recurring in two configurations |
| Inventory effects, no active effects | One missing VBO preview sleeve pixel |
| Controls rebuild `run-dj39_l1r` | One yellow splash pixel at (732, 83), display lists. [Earlier cases](history/worldless-title-screen.md) |
| Title panorama | 433 pixels (`run-qdczcq7w`) |
| [Worldless window sweep](history/worldless-window-composition.md) | 358 pixels at 743 × 481; 239 and 494 at 744 × 482. No intermediate snapshots. See [title panorama](history/title-panorama.md) |

## Not yet verified

Broader live gameplay. The [live world and pause lifecycle](history/live-window-composition.md) matches in all four
configurations.
