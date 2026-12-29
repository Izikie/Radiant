# Worldless Add Server and Edit Server

Minecraft 26.3's `Screen` extracts the background into a separate stratum.
`ManageServerScreen` extracts the registered resource-pack control and action
buttons through `Screen`, then extracts the title, labels and two `EditBox`
fields into screen content. Radiant submits the legacy dirt quad in the
background stratum and reuses the in-world `GuiScreenAddServer` content
extraction for both forms. The shared extraction keeps the legacy layout,
button sprites, selection blend and field-before-button draw order.

## Same-frame comparisons

The 743×481 fixture opens Add Server from Multiplayer before a world loads,
cancels it, then reopens it and saves a local fixture entry. It opens Edit
Server twice on that entry to exercise Cancel and Save. It checks both field
values, focus and borders, text selection, the title and labels, and all
three buttons, including disabled Save and hover states. Each form changes
the resource-pack setting. The fixture reloads `servers.dat` after each
action to verify the name, address and resource-pack setting that persisted.
Shader packs, antialiasing and anisotropic filtering were off.

At `94d63332`, the fixture matched 124/124 populated frames, including all
32 Add Server and 32 Edit Server frames, with zero differing RGB pixels and
zero Vulkan validation errors (`run-8v3kiysg`). Save and Cancel passed for
both forms in every configuration.

| Configuration | Exact populated frames | Add Server visible | Edit Server visible |
| --- | ---: | ---: | ---: |
| Display lists | 31/31 | 8 | 8 |
| Display lists with render regions | 31/31 | 8 | 8 |
| VBOs | 31/31 | 8 | 8 |
| VBOs with render regions | 31/31 | 8 | 8 |

Production `check.py` at `94d63332` matched 103/103 populated frames before
the fixture (`run-gnucq5x_`) and 67/67 after rebuilding production classes
(`run-to813hw_`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-manage-server.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-manage-server.py renderer-port/local/parity/runs/run-8v3kiysg
python renderer-port/tools/check.py
```
