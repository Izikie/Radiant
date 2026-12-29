# Worldless Create New World

Minecraft 26.3's `CreateWorldScreen` registers its tab navigation,
active tab controls and footer buttons through `TabManager` and
`HeaderAndFooterLayout`. The inherited `Screen` extraction separates
the background from the controls. `CreateWorldScreen` supplies a tab
header texture in the background stratum and a footer separator in the
content stratum.

Radiant feeds the same strata with the 1.8.9 dirt background, title,
active form controls, help text and footer buttons. The legacy layout
uses the More World Options and Done buttons to switch between the name
and seed pages. The full-screen dirt tile provides the background
without the modern header or footer sprites. Both backends draw the
same form state, including the text fields' caret and selection
geometry.

## Same-frame comparisons

The 743 × 481 fixture opens Create New World through Singleplayer. It
samples the name and seed forms, the disabled Create button for an empty
name, text selection, Survival, Hardcore and Creative modes, all nine
button sprites and labels, the disabled Hardcore options, structures,
commands and bonus-chest toggles, Flat customization, and the Amplified
notice. It clicks through Flat customization and its Cancel button,
verifies that Create New World Cancel returns to the world list, and
checks the settings passed to world creation by intercepting the server
launch. Shader packs, antialiasing and anisotropic filtering were off.

The fixture matched 131/131 populated frames at `d88a1dd7`, including
all 68 Create New World frames, with zero differing RGB pixels and zero
Vulkan validation errors (`run-epog5bqz`). The working copy also
contained unrelated refactoring in `Minecraft.java` during the fixture
run.

| Configuration | Exact populated frames | Exact Create New World frames |
| --- | ---: | ---: |
| Display lists | 34/34 | 17/17 |
| Display lists with render regions | 32/32 | 17/17 |
| VBOs | 32/32 | 17/17 |
| VBOs with render regions | 33/33 | 17/17 |

The first production check ended during a concurrent edit in
`Minecraft.java` after 19 exact frames and zero differing pixels
(`run-xz8gre2p`). The clean production check at `d88a1dd7` matched
102/102 populated frames across all four configurations with zero
differing RGB pixels and zero Vulkan validation errors
(`run-9u14il8c`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-create-world.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-create-world.py renderer-port/local/parity/runs/run-epog5bqz
python renderer-port/tools/check.py
```
