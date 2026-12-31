# Worldless incompatible shader-pack confirmation

Minecraft 26.3's `ConfirmScreen` registers the heading, multiline message and two choices in the
screen content layer. Radiant's shader-pack dialog reuses the legacy confirmation drawing and
submits its dirt backdrop separately.

The fixture selects a local metadata-only shader pack that declares a newer OptiFine release. It
captures the real confirmation while hovering Yes and No, then declines the pack and checks the
return to Shaders. The six pre-port OpenGL captures are in `run-km81wbn6`.

## Verification

Production `check.py` at `47a758bc` matched 97/97 populated frames (`run-620kesn7`) with zero differing RGB
pixels and zero Vulkan validation errors after rebuilding production classes.

The pre-port capture opened before OptiFine translations loaded and showed the raw localization
keys. A repeat with the legacy dialog and translations loaded (`run-auh4of4i`) matched the six final
OpenGL PNGs byte for byte.

At `47a758bc`, all 24 captures for this screen matched the OpenGL window back buffer at 783 × 481
with zero differing RGB pixels and zero Vulkan validation errors. The fixture used display lists and
VBOs with render regions on and off, with shader packs, antialiasing and anisotropic filtering off
during drawing and readback (`run-0cocmhgl`).

[Shared fixture and reproduction](worldless-shader-options.md#reproduction)
