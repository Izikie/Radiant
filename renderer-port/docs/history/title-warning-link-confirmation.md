# Title screen OpenGL warning link confirmation

Minecraft 26.3's `ConfirmLinkScreen` builds on `ConfirmScreen` with a trusted-link
prompt and three buttons. The shared `Screen` extraction puts the background in
a stratum before the foreground widgets. Radiant uses the same split with the
legacy tiled background, shadowed title and URL, and the Open in Browser, Copy
to Clipboard, and Cancel buttons. The title screen suppresses the security
warning for this trusted link.

The 743×481 fixture enables the OpenGL warning in the main menu on the test
driver and opens the dialog through the real warning hitbox. It checks the
background quad, title and URL glyphs, and the three button labels and sprites.
Each configuration samples three idle frames and three frames for each button
hover. The fixture restores the title after the last capture because
the existing title callback ignores the dialog's callback ID.

At `9ea4e3d5`, the fixture matched 115/115 populated frames, including
all 48 link confirmation frames, with zero differing RGB pixels and
zero Vulkan validation errors across display lists and VBOs with render
regions on and off (`run-_v8n6_nl`). The standard production check at
the same commit matched 97/97 populated frames before the fixture
(`run-_4izn_6s`) and 103/103 after rebuilding production classes
(`run-h7hv6hjf`), both with zero differing RGB pixels and zero
Vulkan validation errors.

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/title-warning-link.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-title-warning-link.py renderer-port/local/parity/runs/run-_v8n6_nl
python renderer-port/tools/check.py
```
