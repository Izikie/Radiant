# Chat screen input bar

Minecraft 26.3's `ChatScreen.extractRenderState` fills the input
background, extracts focused chat history and then extracts the widgets.
Radiant's `GuiChat`
submits the legacy half-alpha black fill and the edit box draws to
the screen-content stratum above the HUD. Focused chat history
continues to draw in the existing HUD chat stratum.

The edit box shares its visible text, horizontal scroll offset,
caret, blink and highlight bounds with OpenGL. The existing
invert and additive blue GUI pipelines reproduce the legacy
`GL_OR_REVERSE` selection. Radiant submits the caret before the
highlight so a selection that covers the caret also inverts it.
Minecraft 26.3 submits the highlight first.

## Same-frame comparisons

The 641×481 fixture opens the chat subclass Radiant uses in-game,
with 25 history messages. It cycles through an empty input with the
caret hidden or visible, text with an append caret, an insert caret,
selection in both directions and a selection in a horizontally
scrolled 100-character input. The verifier checks the background,
glyph, caret and highlight submissions and compares the OpenGL
input drawing with the main framebuffer. Shader packs, antialiasing
and anisotropic filtering are off.

At `f6f4f785`, `run-shc446rz` matched 274/274 populated frames,
including all 146 frames with the input bar visible. The fixture
reported zero RGB differences and zero Vulkan validation errors.

| Configuration | Exact populated frames | Input bar visible | Selection visible | Scrolled selection |
| --- | ---: | ---: | ---: | ---: |
| Display lists | 68/68 | 36 | 15 | 5 |
| Display lists with render regions | 71/71 | 37 | 15 | 5 |
| VBOs | 62/62 | 38 | 15 | 5 |
| VBOs with render regions | 73/73 | 35 | 15 | 5 |

The first production run (`run-bpqjtkjb`) matched all 71 populated
samples, but the display-list benchmark timed out travelling to
the block gallery. Production `check.py` after the fixture rebuild
at `f6f4f785` matched 107/107 populated frames
(`run-80pn_oid`) across all four configurations with zero differing RGB
pixels and zero Vulkan validation errors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/chat-input.init.gradle --seconds 7
python renderer-port/local/parity/fixtures/verify-chat-input.py renderer-port/local/parity/runs/run-shc446rz
python renderer-port/tools/check.py
```
