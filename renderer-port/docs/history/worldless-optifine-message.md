# Worldless OptiFine message dialog

Minecraft 26.3's `AlertScreen` extracts a centered title, wrapped detail and a return button in the
screen content layer. Radiant extracts the existing dirt background, centered labels, font line
spacing and Done button through the shared GUI path.

The fixture enters through the same message helper as the Cape authentication error. It uses a local
error message long enough to wrap and captures the dialog with Done hovered. Done returns to the
Cape screen. The six pre-port OpenGL captures are in `run-t4ufky8j`.

## Verification

Production `check.py` at `4533fcaf` matched 83/83 populated frames (`run-j_oi8g_l`) with zero
differing RGB pixels and zero Vulkan validation errors.

At `47a758bc`, all 24 captures for this screen matched the OpenGL window back buffer at 783 × 481
with zero differing RGB pixels and zero Vulkan validation errors. The fixture used display lists and
VBOs with render regions on and off, with shader packs, antialiasing and anisotropic filtering off
during drawing and readback (`run-0cocmhgl`).

[Shared fixture and reproduction](worldless-shader-options.md#reproduction)
