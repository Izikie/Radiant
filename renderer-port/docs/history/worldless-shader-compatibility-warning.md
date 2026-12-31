# Worldless shader compatibility warning

Minecraft 26.3's `UnsupportedGraphicsWarningScreen` submits centered text and registered choice
widgets. Radiant extracts the dirt backdrop separately from the legacy heading, wrapped explanation,
Back button and Off button.

The fixture opens the Fast Render, antialiasing and anisotropic filtering warnings through the
Shaders button in Video Settings. It clears the triggering option before rendering and hovers both
choices for each warning. Back returns to Video Settings. The six pre-port Fast Render OpenGL
captures are in `run-t4ufky8j`.

Worldless GUI presentation stays active when terrain preview settings are unsupported. The fixture
exercises the anisotropic-filtering flag while opening the GUI preview and restores it before
drawing and comparing.

## Verification

Production `check.py` at `086a94bd` matched 95/95 populated frames (`run-t16i09ow`) with zero
differing RGB pixels and zero Vulkan validation errors.

Production `check.py` for the shared preview fix at `eda5f126` matched 95/95 populated frames
(`run-lsafg9gj`) with zero differing RGB pixels and zero Vulkan validation errors.

At `47a758bc`, all 24 captures for this screen matched the OpenGL window back buffer at 783 × 481
with zero differing RGB pixels and zero Vulkan validation errors. The fixture used display lists and
VBOs with render regions on and off, with shader packs, antialiasing and anisotropic filtering off
during drawing and readback (`run-0cocmhgl`).

[Shared fixture and reproduction](worldless-shader-options.md#reproduction)
