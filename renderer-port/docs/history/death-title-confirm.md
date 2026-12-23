# Death screen return-to-title confirmation

Minecraft 26.3 opens this dialog through `DeathScreen.TitleConfirmScreen`.
The subclass supplies the background, while `ConfirmScreen` lays out and
extracts the prompt and buttons as screen content.

Radiant's `GuiGameOver.TitleConfirmScreen` uses the same background and
screen-content strata. The 1.8.9 dialog uses the default in-world gradient
(`0xC0101010` to `0xD0101010`), the centered prompt at y=70, and the stock
`GuiYesNo` geometry, labels and button sprites. The legacy dialog keeps
its 20-tick button delay.

## Same-frame comparisons

The 743×481 fixed-yaw fixture opens the dialog by clicking Title Screen
on the survival death screen. It checks the gradient, prompt and both
button labels and sprites. It samples the disabled buttons, enabled
buttons, and each hover state. The fixture also compares the pixels the
dialog changes in the main OpenGL framebuffer to the OpenGL comparison
image. Shader packs, antialiasing and anisotropic filtering are off.

Fixture `run-k306x2b8` at `f8911369` matched 464/464 populated frames,
including 130 with the confirmation visible, with zero differing RGB
pixels and zero Vulkan validation errors.

Production `check.py` at `f8911369` rebuilt the client after the fixture.
It matched 103/103 populated frames across all four configurations
with zero differing RGB pixels and zero Vulkan validation errors
(`run-pqjufp0r`).

| Configuration | Exact populated frames | Confirmation visible |
| --- | ---: | ---: |
| Display lists | 112/112 | 33 |
| Display lists with render regions | 113/113 | 32 |
| VBOs | 113/113 | 32 |
| VBOs with render regions | 126/126 | 33 |

Run the fixture from the repository root.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/death-title-confirm.init.gradle --seconds 5
python renderer-port/local/parity/fixtures/verify-death-title-confirm.py renderer-port/local/parity/runs/run-k306x2b8
python renderer-port/tools/check.py
```
