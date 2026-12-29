# Worldless Delete Server confirmation

Minecraft 26.3's `JoinMultiplayerScreen` opens `ConfirmScreen` with a title,
wrapped warning, and Delete and Cancel widgets. `Screen` extracts the
background before the content widgets. Radiant submits the legacy dirt
quad in the background stratum and reuses the in-world `GuiYesNo` content
extraction for the title, warning, and buttons. The dialog uses the existing
legacy layout, widget sprites, and callbacks.

The first fixture run stopped because the dirt quad was missing from the
background stratum (`run-j0g1kj2h`). The dialog's worldless background now
uses the shared background extraction before its existing content extraction.

## Same-frame comparisons

The 743×481 fixture opens Multiplayer before a world loads and seeds a
disposable saved server with a long name. It opens the confirmation twice
and samples six frames each time, cycling through idle, Delete hovered,
and Cancel hovered. The fixture checks the background quad, title glyphs,
wrapped warning, and both button labels and sprite states. Cancel returns
to Multiplayer and keeps the entry in memory and on disk. Delete returns
to Multiplayer and removes the entry from both.

At `eafca2bd`, the fixture matched 101/101 populated frames, including all
48 dialog frames, with zero differing RGB pixels and zero Vulkan validation
errors (`run-_26uqzjc`). Cancel and Delete each passed in all four modes.
Shader packs, antialiasing, and anisotropic filtering were off.

| Configuration | Exact populated frames | Confirmation visible |
| --- | ---: | ---: |
| Display lists | 23/23 | 12 |
| Display lists with render regions | 24/24 | 12 |
| VBOs | 27/27 | 12 |
| VBOs with render regions | 27/27 | 12 |

Production `check.py` at `eafca2bd` matched 68/68 populated frames before
the fixture (`run-1weixl7c`) and 61/61 after rebuilding production classes
(`run-alrjgmc7`). Both runs had zero differing RGB pixels and zero Vulkan
validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-delete-server.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-delete-server.py renderer-port/local/parity/runs/run-_26uqzjc
python renderer-port/tools/check.py
```
