# First-person hands and items: probe record

Superseded detail kept for `rg` lookups of run IDs, capture directories and rejected experiments. The current state is in [the summary](../first-person.md).

Minecraft 26.3's `GameRenderer.renderItemInHand` submits hands and items separately from world features.
At `aac3301f`, Vulkan submits the legacy empty arm as a separate batch after the last world draws.
Both comparison backends clear depth before drawing the arm. It uses the captured legacy projection,
pose, skin, lighting and model parts.

The empty-hand fixture (`run-b6ddrivw`) matched all 73 populated frames across display lists and VBOs
with render regions on and off, with zero differing pixels and zero Vulkan validation errors. Display-list
sample 12 in `run/benchmarks/terrain-pair-9474744584606967669` shows the arm.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/minecart-spawner.init.gradle --warmup 2 --seconds 4`.
The `first-person-items.init.gradle` fixture equips a sword, enchanted sword, stone and ice after its empty-hand
phase for the next comparison.

The production check at `aac3301f` (`run-mn7gz6oa`) had zero pixel differences in its 94 populated
frames and zero Vulkan validation errors. The initial display-list render-regions suite timed out
during travel to the block gallery. The same-mode rerun (`run-wthls565`) completed and matched all
28 populated frames with zero Vulkan validation errors.

At `a7312800`, held items share the hand pass and use the captured culling and depth-write state.
The plain fixture (`run-76emg011`) matched all 76 populated frames across the four configurations,
with zero differing pixels and zero Vulkan validation errors. Its phases are the empty hand,
an iron sword, stone and translucent ice. Reproduce with
`python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/first-person-plain.init.gradle --warmup 2 --seconds 1`.

The enchanted sword still differs by one channel level on a small number of pixels.
In the fixed-phase fixture (`run-d60xdlrf`), sample 20 had 17 differences. The pair is in
`run/benchmarks/terrain-pair-1899912553919515336`. Forcing nearest filtering on both backends
matched all 26 populated frames (`run-np5fvwsx`). A fragment probe of the second glint pass with
linear filtering and replacement blending found 49 pixels with different sampled red values
(`run-czht1i0v`). The fixed-phase diagnostic with slot-dependent fused UV arithmetic left two
color differences per enchanted frame, at (848, 288) and (771, 398) in sample 11
(`run-hiuw0gt7`, `run/benchmarks/terrain-pair-16188223695188496209`).
At `a7312800`, production kept linear filtering and the earlier UV transform.

Reproduce with `python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/first-person-glint-fixed.init.gradle --warmup 2 --seconds 1`.
Set `RADIANT_GLINT_NEAREST=1` for the nearest test or `RADIANT_GLINT_VERTEX_FMA=1` for the
vertex arithmetic test. Use `first-person-glint-probe.init.gradle` with `RADIANT_GLINT_PROBE=texel`
for the red-channel sample probe.

The production check at `a7312800` (`run-hum3od6m`) matched all 44 populated frames across
the four configurations, with zero differing pixels and zero Vulkan validation errors.

At `758c9f8a`, held glint starts with the texture translation and accumulates the coordinate products
with fused multiply-add in quad slot order. The fixed-phase diagnostic with that order
(`run-d09nvwdt`) matched all 47 populated display-list frames. The subsequent animated fixture
(`run-f90795bg`) matched 158 of 182 populated frames across the four configurations. It still had
100 differing pixels, each off by one channel level. The first display-list difference in sample 31
is in `run/benchmarks/terrain-pair-3875424869310918255`.

The live OpenGL feedback run (`run-od381hxi`) matched 18,640 vertex S and T components with the
new arithmetic. The remaining 16 components came from two quads clipped at the bottom of the
feedback viewport. To reproduce that capture, run
`python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/first-person-glint-feedback-live.init.gradle --warmup 2 --seconds 1`
and pass the named log to `first-person-glint-feedback.py`. The script includes the clipped records.

The next glint diagnostic is `first-person-glint-phase-log.init.gradle`. It is prepared locally
and has yet to run. It logs both scroll phases for each mismatched sample. Use
`RADIANT_GLINT_PHASE_0` and `RADIANT_GLINT_PHASE_1` to replay a logged pair, then compare fragment
UVs and sampled texels. The local `first-person-map.init.gradle` fixture prepares a patterned map,
a decoration, and a texture update for the next feature pass.

The production check at `758c9f8a` (`run-qcq_ow10`) matched all 68 populated frames across
the four configurations with zero differing pixels and zero Vulkan validation errors.

At `758c9f8a`, the animated phase log (`run-54b33qyn`) captured five differences at phases
796 and 431 in sample 13. The frozen pair (`run-83jot1yv`, sample 9) reproduced the same
five positions, including (790, 312). The captures are in
`run/benchmarks/terrain-pair-7720866020827104721`.

Set `RADIANT_GLINT_PHASE_0=796` and `RADIANT_GLINT_PHASE_1=431`, then run
`python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/first-person-glint-phase-log.init.gradle --warmup 1 --seconds 1`.
The `first-person-glint-probe.init.gradle` fixture now reads the same phase variables.
The S and T probes (`run-q1bl2tx7`, `run-g4ngeubj`) showed bit differences elsewhere on the sword.
At (790, 312) both second-pass UV components matched in the inspected sample. The replacement-blend
red-channel probe matched all 11 populated frames for the second pass (`run-wdcuew55`) and
all 38 for the first pass (`run-ayu3pgkn`, with `RADIANT_GLINT_FIRST_PASS=1`). To isolate the
remaining difference, probe green and blue inputs and the destination color before each additive draw.

At `fa5a8fab`, the map pipelines sit between the held-glint and block-model pipeline
declarations. The old glint probe's shader replacement matched the map pixels pipeline.
Use `first-person-glint-channels.init.gradle`, which targets the held-glint declaration.
With phases 796 and 431, `RADIANT_GLINT_PROBE=texel-g` and `texel-b` matched all 11 and
22 populated display-list frames for the second draw (`run-2ghxss4p`, `run-6sl9ltcp`).
With `RADIANT_GLINT_FIRST_PASS=1`, the first draw matched all 13 and 14 populated frames
(`run-jt9uk1ce`, `run-qiuigele`). All four probes reported zero Vulkan validation errors.
The fragment shaders encode the sampled channel's low 24 float bits into RGB with
replacement blending. These runs exercise texture sampling before tint, fog and blending.

The `first-person-glint-destination.init.gradle` fixture keeps the captured draws in
their original order and truncates both backends at the same point. With the same frozen
phases, set `RADIANT_GLINT_DRAW_LIMIT=0` to capture before the first draw or `1` to capture
before the second. Use the same display-list run options as the channel probes.
The zero-draw run (`run-j4pz2ej1`) matched all 11 populated frames.
The one-draw run (`run-11yyo39i`) also matched all 11. Both reported zero Vulkan
validation errors. At (790, 312), sample 10 read RGB (113, 113, 113) before the
first draw and (136, 127, 154) before the second. All five regression positions
matched in both destination captures.

The next diagnostic is the second draw's source RGB after tint and any lightmap or
fog operations. Keep phases 796 and 431 and compare that source under replacement
blending. If the sources match, measure blend rounding around the same five positions
using the captured destination from the one-draw run.

## First-person maps

At `fa5a8fab`, the first-person batch submits both map arms, the paper background, the map pixels,
and the decorations in OpenGL draw order. The map pixel draw uses the legacy premultiplied blend
factors and preserves destination alpha. Updating a map invalidates its cached texture snapshot
so the next Vulkan draw uses the new pixels.

The map fixture (`run-g4oaenne`) matched all 116 populated frames across display lists and VBOs
with render regions on and off, with zero differing pixels and zero Vulkan validation errors.
It changes the map pixels and moves the marker, then switches to a steeper view. Display-list
sample 36 in `run/benchmarks/terrain-pair-7860869258526229730` shows both arms and the map.

Reproduce with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/first-person-map.init.gradle --warmup 2 --seconds 2`.

The production check at `fa5a8fab` (`run-y0_efzf1`) matched all 42 populated frames in the three
modes that completed. The display-list run exited before its first populated comparison because
the window size changed. The display-list rerun (`run-yhns6rwr`) matched 10 of 10 populated
frames. Both runs reported zero differing pixels and zero Vulkan validation errors.

## Frozen glint source and tint

At phases 796 and 431, `first-person-glint-source.init.gradle` keeps the fixed-function
OpenGL color path and the production Vulkan held-glint shader. It uses ONE/ZERO blending on
both, so the final visible glint draw supplies the captured color. In `run-qzdfreeq`, 9 of
11 populated display-list frames matched. Samples 9 and 10 differed at the same seven pixels,
with a maximum channel error of one and zero Vulkan validation errors. Sample 10 at (790, 312)
read OpenGL RGB (70, 35, 112) and Vulkan RGB (71, 35, 112). Captures are in
`run/benchmarks/terrain-pair-4095425590240873424`.

`first-person-glint-tint-only.init.gradle` disables fixed-function fog and lightmap during
the glint draws and removes those operations from the held-glint fragment shader. It matched
9 of 11 populated frames in `run-sti9o76i`, with four pixels off by one channel level in
each of samples 9 and 10 and zero Vulkan validation errors. At (790, 312), OpenGL wrote
(72, 36, 114) and Vulkan wrote (72, 36, 115). The OpenGL state trace showed fog disabled
at every glint call and recorded both enabled and disabled lightmap states. Captures are in
`run/benchmarks/terrain-pair-3855614212371296699`.

Run either fixture with the same frozen phase environment, `--mode list --warmup 1 --seconds 1`.
The remaining source difference already appears at texture modulation by vertex tint. Next,
inspect the tint and blue texel bits at (790, 312) and compare the fixed-function output
against float and integer modulation and UNORM conversion around the half-step. The source
captures show a mismatch before additive blending.

At the same frozen phases, `first-person-glint-modulation.init.gradle` with
`RADIANT_GLINT_PROBE=modulated-b` encodes the low 24 bits after an explicit shader
texture × tint multiplication. All 33 populated display-list frames matched
(`run-ortbw8vv`). At (790, 312), sample 20 encodes blue as `0xe64fea`, which is
114.706254 in byte units. The prior blue texel probe gives approximately 0.56228554,
and the blue tint byte is 204. Sample 20 is in
`run/benchmarks/terrain-pair-17062585523132732203`.

The explicit shader multiplication written straight to the UNORM attachment with
replacement blending matched all 34 populated frames (`run-0r9abm0x`,
`first-person-glint-shader-tint.init.gradle`). Both backends wrote (72, 36, 115)
at (790, 312) in sample 20 of `run/benchmarks/terrain-pair-8836285812458050702`.
The fixed-function tint-only run wrote blue 114 there. Rounding the Vulkan
sample to 8 bits before modulation was rejected. It produced 9,448 differing pixels
in each of five frames (`run-l4uhim9a`, `first-person-glint-quantized-texel.init.gradle`).
All three runs reported zero Vulkan validation errors. Next, compare the fixed-function
texture environment against the explicit shader with white tint and, if needed, a
controlled color ramp to distinguish a sampling difference from modulation precision.

At phases 796 and 431, the replacement-blend white-tint fixture
`first-person-glint-white-tint.init.gradle` matched 10 of 12 populated display-list frames
(`run-4tukdz33`). Both differing samples had the same four one-level RGB differences.
Sample 8 at (834, 272), (769, 325), (844, 346), and (733, 472) produced OpenGL grayscale
bytes 209, 112, 162, and 120 and Vulkan bytes 210, 113, 163, and 119. The first and last
also differed in the tinted capture. The white-tint pair is in
`run/benchmarks/terrain-pair-11892040934870676547`.

The equivalent white-tint OpenGL fragment shader fixture,
`first-person-glint-shader-white.init.gradle` (`run-dgd_42r8`), matched all 11 populated
frames and reproduced Vulkan's bytes at those four positions in sample 8 of
`run/benchmarks/terrain-pair-17695707343270008161`. Both runs reported zero Vulkan
validation errors. White tint is passed through both captures. Use the same
`--mode list --warmup 1 --seconds 1` command and phase variables. The difference survives
white tint and disappears with explicit shader sampling. Next, compare fixed-function and
shader output with nearest filtering on the bound glint texture in both backends to test
whether linear filter weights account for the difference.

With nearest minification and magnification at phases 796 and 431, the white-tint
fixed-function fixture matched 11 of 13 populated display-list frames
(`first-person-glint-white-tint-nearest.init.gradle`, `run-k_emyk4i`). Each differing
frame had one differing pixel. At (794, 352), sample 8 in
`run/benchmarks/terrain-pair-5543643580777160109` has grayscale 109 in OpenGL and 163
in Vulkan. The equivalent explicit OpenGL fragment shader matched all 17 populated
frames (`first-person-glint-shader-white-nearest.init.gradle`, `run-z2comhvk`).
Both runs used `--mode list --warmup 1 --seconds 1` with the frozen phase variables
and reported zero Vulkan validation errors. The residual can occur without linear
filtering. Next, use a nearest-filtered texture that encodes texel indices to identify
the selected row and column at (794, 352), then compare the explicit shader UV against
that boundary for each glint draw.

The nearest-index fixture `first-person-glint-nearest-indices.init.gradle` uses
the original 64×64 dimensions and writes column and row to red and green. With
both draws at phases 796 and 431, 25 of 30 populated frames matched
(`run-8ypbg9sl`). Sample 21 of `run/benchmarks/terrain-pair-6885485410130367084`
selects (14, 49) on fixed-function OpenGL and (15, 49) on Vulkan at (736, 435).
At the previous (794, 352) regression, both selected (17, 46) in this capture.
The first-draw-only run matched 30/30 (`run-ye9f4sti`), with both backends
selecting (11, 61) at (794, 352) and (12, 0) at (736, 435) in sample 20 of
`run/benchmarks/terrain-pair-1820729491523424444`. Use `--mode list --warmup 1
--seconds 1` and set `RADIANT_GLINT_FIRST_PASS=1` for the first-draw-only run.

The explicit shader fixture `first-person-glint-nearest-boundary.init.gradle`
encodes each UV's signed distance to the nearest integer in texel units. It uses
2⁻²⁰ steps and clamps to ±2047 steps. With both draws, 17/17 populated frames
matched (`run-xgdfx0x8`). At (736, 435), sample 12 of
`run/benchmarks/terrain-pair-4660409527274060405` encodes zero column distance
in both backends. At (794, 352), both encoded axes saturated below the nearest
integer, so this run did not isolate the original boundary crossing. With only
the first draw, 14/17 frames matched (`run-z04d7qam`). In sample 11 of
`run/benchmarks/terrain-pair-11627272176374322523`, all 80 decoded differences
were in the row coordinate at 4 or 8 probe steps. Neither target pixel differed.
Use the same phase variables, `--warmup 1 --seconds 2`, and the draw selector above.
All four runs reported zero Vulkan validation errors. Next, pin the held-item
modelview across fixtures and capture raw column UV near (736, 435) so the
texel-selection result and the shader coordinate can be compared at full precision.

The local fixtures `first-person-glint-pinned-indices.init.gradle` and
`first-person-glint-pinned-column.init.gradle` reset the modelview before the
enchanted item's first-person transforms and fix equip and swing at zero. Both
use `RADIANT_GLINT_PHASE_0=796`, `RADIANT_GLINT_PHASE_1=431` and
`--mode list --warmup 1 --seconds 2`. The nearest-index fixture reproduced a
single differing pixel in all eight enchanted frames (32/40 populated frames
exact, `run-ngx5cgim`). Sample 24 of
`run/benchmarks/terrain-pair-18132802326719063856` selects column 14 in OpenGL
and column 15 in Vulkan at (736, 435), with row 49 in both.

The raw shader column fixture deliberately exposes sub-texel differences
(37/45 populated frames exact, `run-x2vtbm1u`). Sample 24 of
`run/benchmarks/terrain-pair-6154624246057750206` encodes low float bits
`0x4effff` in OpenGL and `0x4f0000` in Vulkan at the same pixel. Unwrapping
against the observed texel boundary gives 206.999984741 and 207.0 texels,
one float step apart and on opposite sides of the nearest-filter selection.
Both runs completed with zero Vulkan validation errors. Next, capture the
covering triangle's second-draw vertex S and clip W with the pinned pose
to distinguish a vertex-UV difference from rasterizer interpolation.

The local `first-person-glint-pinned-vertices.init.gradle` fixture captures
second-draw OpenGL feedback with clip W and writes Vulkan vertex values to
individual pixels. The OpenGL probe scales projection X and Y by 1/4 during
feedback to retain the off-screen corners, then restores the projection.
Use the same phases and display-list settings as the pinned column probe.
Sample 25 of `run/benchmarks/terrain-pair-3519151874345928289`
(`run-19t5kj3l`, zero Vulkan validation errors) contains the Vulkan point
capture. The differing-pixel count includes the probe pixels and the omitted
Vulkan glint draws.

The local decoder `first-person-glint-pinned-vertices.py` identifies the front
quad at (736, 435) by projected coverage and interpolated depth. Its four
S values in mesh order match bit for bit (`404d3d55`, `404a7861`, `405252b6`,
`405517aa`). Clip W matches at slots 0–2 (`3f8cf1a3`, `3f505183`, `3e4a3180`).
At slot 3 it is `3ef83c47` in OpenGL and `3ef83c46` in Vulkan. Vulkan's
covering triangle is 0/1/3. The scaled OpenGL feedback reports 0/1/2 at the
sample position, and several corners are outside the unscaled viewport.
Next, compare the fragment S probe with explicit OpenGL triangles at the
original projection and measure the effect of clip-space clipping.

At phases 796 and 431, `first-person-glint-original-projection.init.gradle`
compares the pinned fragment S probe with OpenGL quads and both explicit
triangle splits at the original projection. Set `RADIANT_GLINT_GL_MODE`
to `quad`, `13` or `02`, and use `--mode list --warmup 1 --seconds 1`.
The quad sample 20 of `run/benchmarks/terrain-pair-10484647261442985592`
(`run-xieuu0sp`) and the 1–3 split sample 20 of
`run/benchmarks/terrain-pair-7547214448895758030` (`run-h9siewwb`) both
read `0x4effff` on OpenGL and `0x4f0000` on Vulkan at (736, 435).
With 0–2 triangles, the OpenGL pixel retains the base sword color under
the glint depth-equal test. Sample 20 of
`run/benchmarks/terrain-pair-16122205712989945163` (`run-ln0iubos`)
reads `0x7c7c7c` on OpenGL and `0x4f0000` on Vulkan. The base sword uses
quads in both runs. The probe encodes raw float bits in RGB on pixels
where the glint draws.

`first-person-glint-original-projection.py` finds the nearest clipped
feedback triangle at the pixel. The quad and 0–2 split produce the same
feedback vertices there. The 1–3 split has different clip intersections.
Perspective interpolation in double precision from those feedback
vertices predicts S at 207.000032 texels for the quad and the 0–2 split,
and 207.000023 texels for the 1–3 split. Both estimates lie above the
boundary while the measured OpenGL fragment lies one float step below it.

Set `RADIANT_GLINT_GL_MODE=quad` and `RADIANT_GLINT_GUARD_BAND=1` to
scale the OpenGL comparison projection's X and Y by 1/4 and expand
its viewport by 4 around the same center. This retains the projected
pixel positions and moves the side clipping planes outside the covering
triangle. Sample 20 of `run/benchmarks/terrain-pair-1831492026753439907`
(`run-_a7j0fku`) still reads `0x4effff` and `0x4f0000` at (736, 435).
The residual survives removal of OpenGL's side clipping for that triangle.
The quad, triangle and expanded-viewport runs reported zero Vulkan
validation errors.
Next, compare fragment inverse W at that pixel and test Vulkan side clipping
with the same expanded viewport before changing the draw or interpolation.

At phases 796 and 431, `first-person-glint-inverse-w-and-vulkan-guard.init.gradle`
keeps the OpenGL comparison at its original projection with the explicit
1–3 split. Set `RADIANT_GLINT_GL_MODE=13` and
`RADIANT_GLINT_COMPONENT=w` to capture fragment inverse W. The ordinary
Vulkan viewport matched 15/15 populated frames (`run-s23udqdy`).
With `RADIANT_GLINT_VK_GUARD=1`, the Vulkan held-glint vertex shader
scales clip X and Y by 1/4, and the draw expands the viewport around
the same center with the original scissor. This matched 24/24 populated
frames (`run-9s3fr01t`). At (736, 435), both backends encoded
`0xbda4ee` in the low 24 bits in ordinary sample 10 and expanded
sample 14 of captures `terrain-pair-18070518457665375539` and
`terrain-pair-45556621251556270`.

With the expanded Vulkan viewport and `RADIANT_GLINT_COMPONENT=s`,
sample 14 of `terrain-pair-13626344283143275344` (`run-8irfmm58`)
still encodes `0x4effff` on OpenGL and `0x4f0000` on Vulkan at that
pixel. All three runs used `--mode list --warmup 1 --seconds 1` and
reported zero Vulkan validation errors. The one-step S difference
survives removing either backend's side clipping for the covering
triangle, with matching inverse W.

`first-person-glint-noperspective-plane.init.gradle` with
`RADIANT_GLINT_VK_PLANE=1` and the expanded Vulkan viewport sends S/W
as a screen-linear varying and reconstructs S using fragment inverse W.
At the same phases and display-list settings, sample 20 of
`terrain-pair-735215431027702078` (`run-7374987p`, zero validation errors)
encodes `0x4effff` on OpenGL and `0x4f0002` on Vulkan at (736, 435).
The six differing frames each have 30,311 differing probe pixels. The
expanded-viewport control with normal interpolation had 10,690 per
differing frame. Keep the normal Vulkan varying. Next, replay the
captured vertex S on OpenGL with an identity texture matrix and compare
the original and replayed S/W at the same pixel.

`first-person-glint-texcoord-replay.init.gradle` captures S/W in four
interleaved OpenGL modes. The first two use the original texture matrix
with array and immediate triangles. The other two replay the transformed
UV words with an identity texture matrix, also using immediate and array
triangles. Vulkan uses the same smooth varying in all modes. Use phases
796 and 431 with `RADIANT_GLINT_GL_MODE=13`, the ordinary viewports, and
`--mode list --warmup 1 --seconds 4`. In `run-28imbb0z`, the seven
populated enchanted frames with the original matrix each differ at
8,751 pixels. The seven replay frames match exactly. There were zero
Vulkan validation errors.

Samples 37, 38, 39, and 40 of `terrain-pair-8995251567630962543`
show all four modes. At (736, 435), multiplying S by the shared inverse
W rounds to the same `0x99585c` encoding in each mode and backend. This
probe therefore resolves the surrounding S/W differences while the
target still needs a raw S comparison. Capture raw S under the four
OpenGL modes, then compare GPU-rasterized point S with OpenGL feedback.

The replay fixture and decoder are under `renderer-port/local/parity/fixtures/`.
For the raw S run, change the OpenGL probe expression
`coord.s * gl_FragCoord.w` to `coord.s` and the Vulkan expression
`uv.x * gl_FragCoord.w` to `uv.x` in a local copy of the fixture. Keep the
four labeled replay modes and the same run settings. Set
`RADIANT_GLINT_PHASE_0=796`, `RADIANT_GLINT_PHASE_1=431`,
`RADIANT_GLINT_GL_MODE=13`, `RADIANT_GLINT_GUARD_BAND=0`, and
`RADIANT_GLINT_VK_GUARD=0`. Check (736, 435) in each mode against the
original raw S encodings `0x4effff` and `0x4f0000`.

`first-person-glint-texcoord-raw-s.init.gradle` ran that comparison at phases
796 and 431 in `run-nf0s1u6l`. Samples 37–40 of `terrain-pair-1533800659344301433`
cover the four draw modes. At (736, 435), both original OpenGL draws read
`0x4effff` against Vulkan's `0x4f0000`. Both identity-matrix replays read
`0x4f0000` and match Vulkan across the frame. All six enchanted samples with
the original matrix differ at 10,690 probe pixels each. The run reported zero
Vulkan validation errors.

`first-person-glint-texture-points.init.gradle` draws each original and
replayed vertex separately in the comparison framebuffer. It shrinks the
projection in X and Y so the points fit the viewport and reads each pixel
before drawing the next point. In `run-3rcqlcd0`, the original matrix's
rasterized S matches point feedback for all 200 vertices of each pass. The
replayed points match the submitted words. Those words differ from point
feedback at 3 vertices in pass 0 and 14 vertices in pass 1, all in quad
slots 1 and 2. For example, pass 1 vertex 1 reads `0x404a7860` in point
feedback and submits `0x404a7861`.

`first-person-glint-raster-s-replay.init.gradle` replays those 17 measured
S words in the same two passes. In `run-yt3h5pxo`, the seven enchanted
frames with the measured words match across the frame, including the three
that retain the original OpenGL texture matrix. The seven controls still
differ at 10,690 probe pixels each. Sample 40 of
`terrain-pair-13921820288569020836` reads `0x4effff` at (736, 435) in
both backends with original OpenGL coordinates and measured Vulkan S.
Both runs used `--mode list --warmup 1 --seconds 4` and reported zero
Vulkan validation errors.

`first-person-glint-x-first.init.gradle` starts with the texture
translation and fuses the X product before the Y product in every
slot. It alternates that order with the current submission arithmetic.
With normal textures and blending at phases 796 and 431, `run-2iz39rgw`
matched every populated frame using the X-first variant. The existing
order differed at five pixels in seven frames. Its maximum channel
error was one. Samples 35 and 36 of `terrain-pair-8644941150656087200`
show the existing and candidate orders. The display-list run used
`--warmup 1 --seconds 4` with zero Vulkan validation errors.

`first-person-glint-x-first-sweep.init.gradle` keeps the X-first order
and interleaves the frozen pair with the live glint clock.
`run-ge45xp3x` matched 233/233 populated frames across display lists
and VBOs with render regions on and off using
`--warmup 1 --seconds 3`. There were zero differing pixels and zero
Vulkan validation errors. At `3080ceea`, the held-glint submission uses
that order for both texture coordinates.

The production check at `3080ceea` (`run-7mlvdkge`) matched all 104
populated frames across the four configurations, with zero differing
pixels and zero Vulkan validation errors.

The restored production build passed 116/116 populated frames across
display lists and VBOs with render regions on and off, with zero pixel
differences and zero Vulkan validation errors. The production check
recorded `38bd0d6f` in `run-4dl98bbn`. Its summary is
`renderer-port/local/parity/port-resume-texgen-production-summary.log`.
