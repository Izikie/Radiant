# In-game sign editor

Minecraft 26.3's `AbstractSignEditScreen` extracts the title, button and sign content in the in-game screen.
`SignEditScreen` supplies a GUI sprite for the board and optional post. Radiant uses the same screen strata and
submits the legacy sign model and text to the existing GUI picture-in-picture pass. This preserves the 1.8.9
model transforms, text placement, standing post and blinking `> <` cursor. The picture-in-picture quad
composites over the screen widgets to reproduce the sign's legacy depth priority on short windows.

Production `check.py` at `412baa6e` matched 112/112 populated frames before the fixture (`run-okwdbq6y`) and
99/99 after the production rebuild (`run-ha9kcv72`). Both runs covered all four configurations with zero
differing RGB pixels and zero Vulkan validation errors.

The fixed-yaw 743×481 fixture matched 209/209 populated frames with zero differing RGB pixels and zero Vulkan
validation errors (`run-jr8ci5vi`). Each configuration captured 16 editor frames. The fixture opened standing
and wall signs through the client entry point, selected each line, and compared cursor-on and cursor-off states.
It measured the gradient, title, board, post, individual text lines, and Done button in the main OpenGL framebuffer
and checked the comparison framebuffer at each draw.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/in-world-sign-editor.init.gradle --seconds 3
python renderer-port/local/parity/fixtures/verify-in-world-sign-editor.py renderer-port/local/parity/runs/<fixture-run>
```
