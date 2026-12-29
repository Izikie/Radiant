# Worldless Direct Connect

Minecraft 26.3's `Screen` extracts the background into its own stratum.
`DirectJoinServerScreen` extracts the registered Join Server and Cancel
buttons through `Screen`, then extracts the title, address label and
`EditBox`. Radiant submits the legacy dirt quad in the background stratum
and reuses the in-world `GuiScreenServerList` content extraction. This
keeps the legacy widget layout, draw order, colors and selection blend.

## Same-frame comparisons

The 743×481 fixture opens Direct Connect from Multiplayer before a world
loads. It samples an empty address with a caret, typed text, and a scrolled
address with a selection. It checks the dirt quad, title, field label, field
border and fill, and both button labels and sprites, including disabled and
hovered states. Cancel returns to Multiplayer and the screen restores the
address when reopened. The fixture intercepts the Join Server callback at
the connection boundary to check the submitted address locally. Shader
packs, antialiasing and anisotropic filtering were off.

At `f8b8132f`, the fixture matched 99/99 populated frames, including all
40 Direct Connect frames, with zero differing RGB pixels and zero Vulkan
validation errors (`run-4vpmg9m_`). Both button actions passed in every mode.

| Configuration | Exact populated frames | Direct Connect visible |
| --- | ---: | ---: |
| Display lists | 23/23 | 10 |
| Display lists with render regions | 25/25 | 10 |
| VBOs | 26/26 | 10 |
| VBOs with render regions | 25/25 | 10 |

Production `check.py` at `f8b8132f` matched 88/88 populated frames before
the fixture (`run-cnj02i19`) and 94/94 after the fixture rebuild
(`run-mnxym_xk`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-direct-connect.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-direct-connect.py renderer-port/local/parity/runs/run-4vpmg9m_
python renderer-port/tools/check.py
```
