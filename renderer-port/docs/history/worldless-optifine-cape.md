# Worldless OptiFine Cape

In Minecraft 26.3, `OptionsSubScreen` registers its heading, settings and footer as widgets.
`Screen` extracts the background, the screen content and deferred elements in order. Radiant uses
those GUI layers for the Cape screen's tiled dirt background, title, status message and buttons.

The fixture enters through the OptiFine Cape button in Skin Customization. It captures the initial
screen, the real Reload Cape status, the visible Copy Editor Link button with a fixture URL, and
button hover. Done returns to Skin Customization. The six pre-port OpenGL captures are in
`run-t4ufky8j`.

## Verification

Production `check.py` at `36618c2f` matched 131/131 populated frames (`run-xgo3fb6l`) with zero
differing RGB pixels and zero Vulkan validation errors.

At `47a758bc`, all 24 captures for this screen matched the OpenGL window back buffer at 783 × 481
with zero differing RGB pixels and zero Vulkan validation errors. The fixture used display lists and
VBOs with render regions on and off, with shader packs, antialiasing and anisotropic filtering off
during drawing and readback (`run-0cocmhgl`).

[Shared fixture and reproduction](worldless-shader-options.md#reproduction)
