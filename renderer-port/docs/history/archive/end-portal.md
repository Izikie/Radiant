# End portal surface: probe record

Superseded detail kept for `rg` lookups of run IDs, capture directories and rejected experiments. The current state is in [the summary](../end-portal.md).

At `c8f80fe1`, Vulkan captures the eye plane and texture matrix for each legacy layer, interpolates projective texture
coordinates, and submits the alpha-blended sky layer followed by the additive portal layers. The full fixture
(`run-0imx0qsf`) matched 3 of 37 populated frames across the four configurations. It reported 5,007 differing pixels
in total, a maximum channel error of 16, and zero Vulkan validation errors. The first display-list difference is
sample 3 in `run/benchmarks/terrain-pair-6990971899748810820`. The differences in the inspected image pairs are
confined to the portal surface.

The base-layer-only display-list diagnostic (`run-8fwku709`) matched 0 of 5 populated frames. It reported 734 differing
pixels in total and a maximum channel error of 15. Its paired captures are in
`run/benchmarks/terrain-pair-267253281738161148`. The base layer alone reproduces the discrepancy.

The restored production check (`run-tleik3vh`) matched 41 of 41 populated frames with zero Vulkan validation errors.
It leaves the End portal comparison to the fixture above.

- Run the full fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/end-portal.init.gradle --warmup 2 --seconds 6`.
- Run the base-layer fixture with `python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-layers.init.gradle --warmup 2 --seconds 3`.

The display-list coordinate diagnostic (`run-vl7l_4xq`) measured Q differences up to about `2.4e-7` for the first
reported quad. OpenGL feedback split that quad along vertices 0 and 2. The Vulkan quad indices split it along 1 and 3.
OpenGL reported nearest filtering for both minification and magnification.

- Matching the feedback diagonal and changing the arithmetic (`run-q5m7105o`) left 608 differing pixels across five
  mismatched frames.
- Replaying the coordinates from OpenGL feedback for accepted, unclipped quads (`run-7jrtfsjw`) left 356 differing
  pixels across five mismatched frames. The sample pairs are in `run/benchmarks/terrain-pair-15854521571568612134`.
- Using Vulkan `textureProjLod` with the production coordinate calculation (`run-ag671quy`) left 794 differing
  pixels across six frames.

- Explicit wrapping and `texelFetch` (`run-51yanweb`) left 701 differing pixels across five frames.
- Setting Q to the same constant on both backends (`run-b9vi8dit`) matched all five populated display-list frames.
  This fixture changes both renderers. It isolates the mismatch to the legacy Q path under the tested camera and
  layer conditions. The production renderer still uses eye-linear Q.

The diagnostic overrides are under `renderer-port/local/parity/fixtures/`. Reproduce the constant-Q experiment with
`python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-constant-q.init.gradle --warmup 2 --seconds 3`.
For the production fix, compare the eye-linear plane evaluation and interpolation at actual pixel centers, then rerun
the full four-mode fixture with the unchanged OpenGL renderer.

After the diagnostics, the restored production check (`run-0e2rv4p0`) matched all 42 populated frames across the four
configurations, with zero Vulkan validation errors.

The direct plane evaluation diagnostic (`run-sr8j1d08`) used the constant object-space Q implied by the translated
eye plane while retaining fixed-function eye-linear Q on OpenGL. The base layer matched 0 of 5 populated display-list
frames, with 1,237 differing pixels and zero validation errors. Sample 4 differed within the portal surfaces in
`run/benchmarks/terrain-pair-15959618394046368585`, with a maximum RGB channel error of 15 for that sample.
Reproduce with `python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-analytic-q.init.gradle --warmup 2 --seconds 3`.

The coordinate-encoded base-layer diagnostic (`run-t0jz9mj0`) replaced the sky texture with a 128 × 128 texture
whose red and green channels encode the column and row. It matched 0 of 5 populated frames, with 726 differing
pixels and zero Vulkan validation errors. Sample 4 had 152 differing pixels in
`run/benchmarks/terrain-pair-15330888186330973446`. At PNG pixel (389, 151), the OpenGL and Vulkan captures
reported RGB (123, 93, 228) and (123, 94, 228), respectively, after lighting and fog.

Reconstructing perspective interpolation at that pixel center gives OpenGL Q ≈ −0.0135243400 and Vulkan
Q ≈ −0.0135245106. The projected texture row before wrapping is approximately −6561.025 in OpenGL and
−6560.943 in Vulkan. Nearest sampling therefore selects row 94 or 95 after wrapping, consistent with the one-row
shift in the capture. Substituting the reconstructed Vulkan Q alone into the OpenGL calculation gives
−6560.942, which crosses the same boundary. The reconstruction uses OpenGL feedback positions and depth to
estimate clip W, so the reported Q and projected rows are estimates. The earlier feedback replay still differed,
leaving raster interpolation and sampling precision to isolate after matching the vertex Q values.

Reproduce with `python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-texels.init.gradle --warmup 2 --seconds 3`.
The local `end-portal-pixel.py` script reconstructs pixel coordinates from the saved sample and its corresponding log.

The unchanged 16-layer fixture (`run-cyic4z6h`) matched 4 of 36 populated frames across the four configurations.
Only the four samples before the portals appeared matched.
It recorded 4,704 differing pixels, a maximum RGB channel error of 15, and zero Vulkan validation errors.
The first mismatch was sample 4 in all four modes. In each pair, the difference bounds covered the portal surfaces.

The restored production check (`run-hu0kf1en`) matched all 44 populated frames across the four configurations,
with zero Vulkan validation errors.

At `8df96a55`, Vulkan uses the observed fixed-function operation order for eye-space positions and the eye-plane
dot product. The first order tested matched Q at the original camera and failed at an oblique camera. The committed
order matched all 288 distinct vertex observations across both cameras and all 16 layers, using OpenGL
`glDrawArrays(GL_QUADS)` in feedback mode (`run-u2oslnlp`).

With Q matched, a separate texture-matrix arithmetic experiment (`run-pxwvgdej`) matched 65 of 90 populated frames
across both cameras and all four configurations. It recorded 30 differing pixels and zero validation errors. Changing
the quad diagonal to the one reported by OpenGL feedback increased the mismatch count. Precomputing clip positions
and interpolating predivided texture coordinates also left differences.

The oblique-camera diagnostic `run-s0ukx4fz` isolated the mismatch at PNG pixel (462, 122) to zero-based layer 11.
Using a coordinate-encoded texture, sample 12 returned RGB (232, 60, 228) from OpenGL and (233, 60, 228) from Vulkan.
The corresponding capture pair is in `run/benchmarks/terrain-pair-8546913301114097605`. Precomputing Vulkan clip
positions left the same difference at that pixel (`run-hwry4ykz`).

Reproduce the isolated layer on current production with
`python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-oblique-layer.init.gradle --warmup 2 --seconds 4`.

The fragment coordinate diagnostic (`run-geaicsng`) encoded the unwrapped projected column in red and green and the
selected column in blue. The OpenGL diagnostic used a fragment-only compatibility program, keeping fixed-function
vertex generation. At pixel (462, 122), samples 11, 20, and 30 all measured an unwrapped column of approximately
491.999983 on OpenGL and 492.000032 on Vulkan. The selected columns were 235 and 236 after repeat wrapping, consistent
with the isolated fixed-function capture. The pairs are in `run/benchmarks/terrain-pair-6353337795935537218`.
Reproduce with `python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-fragment-coordinate-fine.init.gradle --warmup 2 --seconds 3`.

The production Q fix matched 58 of 69 populated frames in the 16-layer, two-camera fixture (`run-luaa4sda`). Across
the four configurations it left 12 differing pixels, with a maximum channel error of 5 and zero Vulkan validation
errors. The standard production check (`run-k1nj6_d7`) matched all 44 populated frames with zero Vulkan validation
errors.

The separate fragment probes at pixel (462, 122) encoded the low 24 bits of each interpolated float directly as RGB.
In the S probe (`run-xwsgn3qo`), samples 11 and 30 read `0x959b29` on OpenGL and `0x959b2a` on Vulkan in
`run/benchmarks/terrain-pair-10601811499440566565`. In the Q probe (`run-ux9h0avf`), samples 10, 20 and 30 all
read `0x1bb00a` on both backends in `run/benchmarks/terrain-pair-3018316956988684217`. The Q diagnostic matched 24
of 24 frames. Both probes reported zero Vulkan validation errors. The measured S difference is one float step at
this pixel, with the captured Q bits equal.

Reproduce with `python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-fragment-s.init.gradle --warmup 2 --seconds 3`.
Use `end-portal-fragment-q.init.gradle` for the Q probe.

The fused texture-matrix candidate still read `0x959b29` and `0x959b2a` at the target pixel (`run-hwnu8sik`,
samples 10, 20 and 30 in `run/benchmarks/terrain-pair-9028898229547070217`). It reduced the differences elsewhere
in the bit-encoded diagnostic, but left the same target-pixel discrepancy.

Reanalyzing the layer 11 vertex feedback in `run-u2oslnlp` found a one-step S difference at vertex 0 of the
OpenGL triangle covering (462, 122). All 249 selected observations matched this pattern. At that vertex,
OpenGL reported S = −0.28754401206970215 and Vulkan reported S = −0.28754404187202454. The other two vertices
of the triangle matched. The previously tested fused calculation retained the vertex 0 difference.

In the first 500 feedback records, the production calculation matched 2,685 of 4,000 S and T values and
the fused candidate matched 3,339. Of the operation orders that matched all three target triangle vertices,
the best matched 2,737 values across those records. This rules out using either arithmetic change as a
verified parity fix. The perspective reconstruction from feedback did not reproduce the captured fragment bits,
so the vertex comparison alone does not establish how much of the fragment difference comes from interpolation.

Reproduce the analysis with the local scripts `end-portal-target-vertex-s.py` and `end-portal-target-st-orders.py`
under `renderer-port/local/parity/fixtures/`.

The combined layer 11 probe captured four unclipped quads at the oblique camera (`run-co76q7vr`). For the quad
covering PNG pixel (462, 122), vertex 0 was `0xbe9338f8` on OpenGL and `0xbe9338f9` in the Vulkan submission.
The other three S values matched. The feedback draw interfered with the OpenGL fragment probe in this run and in
its two replay variants (`run-ortyt6fr` and `run-h2of5ic5`). The OpenGL capture showed sampled texture colors.
Those runs still captured the vertex values, and Vulkan read `0x959b2a` with production coordinates, `0x959b29`
with live vertex S replay, and `0x959b1b` with live replay and the rotated quad.

Replaying the saved OpenGL S bits on Vulkan without a feedback draw left the production Vulkan quad order in place.
Both backends returned `0x959b29` at (462, 122) in samples 14, 20, 30 and 40 (`run-5_un7o3q`,
`run/benchmarks/terrain-pair-3709671457551180059`). The replay checks all four original S values before applying
the captured values. The target pixel matches, and sample 14 still has 1,089 differing pixels within the portal
bounds in the bit-encoded image. With this encoding, a float step can register as a color difference even when
both backends sample the same texel.

Reproduce the saved-value replay with
`python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-fragment-s-replay.init.gradle --warmup 2 --seconds 3`.
Apply the same replay in `end-portal-oblique-layer.init.gradle` to measure the remaining texel differences
before changing production arithmetic or repeating the full 16-layer fixture.

The restored production check (`run-jek1yms8`) matched all 106 populated frames across the four configurations
with zero differing pixels and zero Vulkan validation errors. The check used production sources at `8dc61d62`.

The oblique-camera layer 11 texel fixture with saved vertex S replay (`run-j4lf3vg5`, display lists) matched 33 of
34 populated frames. Sample 28 had one differing pixel at PNG (486, 143), with OpenGL RGB (129, 140, 228) and
Vulkan RGB (129, 141, 228). At (462, 122), both backends returned RGB (232, 61, 228) in that sample. The capture
pair is in `run/benchmarks/terrain-pair-9799301495803944372`. The replay run reported zero Vulkan validation errors.

A fresh run with production coordinates (`run-tx38qjdo`) differed in all 32 populated frames, with 33 differing
pixels total. All four saved portal sample pairs showed the column difference at (462, 122). The pair directory
is `run/benchmarks/terrain-pair-873161061266519430`. The texture scroll varies with wall-clock time, so compare
the two backends within each sample and use a fixed scroll phase for cross-run comparisons.

Reproduce the replay with
`python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-oblique-layer-s-replay.init.gradle --warmup 2 --seconds 3`.
The ignored init script combines the coordinate texture from `end-portal-oblique-layer.init.gradle` with the
four guarded vertex S substitutions from `end-portal-fragment-s-replay.init.gradle`. The local
`end-portal-compare-texels.py` script reports differing coordinates and RGB values from a capture directory.

On 16,000 S and T values from the first 2,000 saved feedback records in `run-u2oslnlp`, the best tested pair
of partial sums matched 13,091 values. The prior fused candidate matched 13,380, and production matched 10,854.
The feedback also includes a shared vertex at (1.5, 0.75, 4.5) with the same captured Q, model-view matrix,
eye plane, screen position and S matrix row in two quads. The OpenGL S values differ by one float step
(−0.0900685564 and −0.0900685489), while the T matrix translation differs between the observations.
The vertex occupies different quad slots, so this comparison cannot isolate scroll phase from quad assembly.
Repeat with identical full matrices and then probe fragment T and Q at (486, 143) before changing production code.

The fixed-scroll feedback fixture (`run-1y6zkk91`) set the scroll offset to 0.25 and matched all 29 populated
display-list frames with saved S replay. Of six vertices shared across quads with equal full texture and
model-view matrices, eye plane, screen position and captured Q, two still differed in OpenGL feedback. The
vertex at (0.5, 0.75, 4.5) differed by one float step in S between slots 1 and 0. The vertex at (2.5, 0.75, 4.5)
differed by one float step in T between slots 2 and 3. Rotate the input order of the same feedback quad to
test whether the values follow the vertex slot or change with the other positions in the quad.

Reproduce with
`python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-oblique-layer-frozen-feedback.init.gradle --warmup 2 --seconds 3`.
The fixture adds the feedback draw from `end-portal-array-feedback.init.gradle` to the saved S texel replay.
The ignored `end-portal-frozen-feedback.py` script groups the log records by shared vertex and full matrix state.

The production check (`run-lv96zp7_`) matched all 107 populated frames across the four configurations with
zero differing pixels and zero Vulkan validation errors. It ran before the fixed-scroll probe.

At scroll phase 0.25, four cyclic rotations of each of the four unclipped layer 11 OpenGL feedback quads
produced 16 vertex groups with all four slots observed (`run-554vr4r1`). Eight groups changed S or T by one
float step. In each changing group slots 0 and 3 agreed, and slots 1 and 2 agreed. Q stayed equal within
each group. For the quad starting at (0.5, 0.75, 3.5), the vertex at (0.5, 0.75, 4.5) read S = −0.287544
in slots 0 and 3 and S = −0.28754404 in slots 1 and 2. The fixture rotated only the feedback input.
The saved S texel replay still matched 27 of 27 populated display-list frames.

Reproduce with `python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-oblique-layer-rotated-feedback.init.gradle --warmup 2 --seconds 3`.
Use the ignored `end-portal-rotated-feedback.py` script to group the records by quad, vertex and matrix state.

With saved S replay, the phase sweep `run-2xt1rl5x` matched 43 of 46 populated display-list frames. The other
three samples had one differing pixel each. Sample 37 reproduced the original difference at PNG
(486, 143), with OpenGL RGB (129, 140, 228) and Vulkan RGB (129, 141, 228). Samples 22 and 47 differed at
(402, 118). The capture directory is `run/benchmarks/terrain-pair-11533713628554598089`.

The fixed-phase run `run-es8fuo77` reproduced the original row difference with the scroll set to
`17510 / 700000.0F`. It matched 1 of 24 populated frames, with 23 differing pixels total. Set
`RADIANT_PORTAL_PHASES=17510` and `RADIANT_PORTAL_PHASE_STEP=0`, then run
`python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-oblique-layer-phase-sweep.init.gradle --warmup 2 --seconds 2`.
The corresponding pair directory is `run/benchmarks/terrain-pair-10946129050590774641`.

At the fixed phase, the fragment probes with saved S replay measured T bits `0x897173` on OpenGL and
`0x897172` on Vulkan at (486, 143) in all 22 populated frames (`run-q48eht6w`). The Q probe matched
`0x1bb014` in all 22 frames (`run-_eub809_`). The projected T/Q bits were `0xe20002` and `0xe20000`,
respectively (`run-ulyddqxz`). Capture paths are in the named logs. Use the fixed-phase environment above
with `end-portal-oblique-layer-fragment-t.init.gradle`, `end-portal-oblique-layer-fragment-q.init.gradle`
or `end-portal-oblique-layer-fragment-row.init.gradle` in the same command.

The diagnostic replay of OpenGL vertex T, with saved S replay active, matched all 30 populated frames
at that phase (`run-am_arx_3`). Reproduce with `end-portal-oblique-layer-fixed-t-replay.init.gradle`.
The local `end-portal-slot-st-orders.py` script matched all 21,600 selected S and T values by rounding
the X product first in slots 0 and 3, the Z product first in slots 1 and 2, and fusing the other
product and the Q translation in that order. At `ee793d0a`, Vulkan uses this operation order. The
fixed-phase coordinate-texture fixture without either replay matched 23 of 23 populated display-list
frames (`run-myp2d4uk`). Reproduce it with `end-portal-oblique-layer-phase-candidate.init.gradle` and the
same fixed-phase environment.

The 16-layer, two-camera run at `ee793d0a` (`run-jpc47_ie`) matched 179 of 193 populated frames across
all four configurations, with 15 differing pixels, a maximum channel error of 6 and zero Vulkan
validation errors. Differences occurred in both poses. The first display-list sample difference
was at (402, 171) in `run/benchmarks/terrain-pair-4667972492480272405`, sample 21. Reproduce the
full run with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/end-portal-poses.init.gradle --warmup 2 --seconds 6`.

The standard production check at `ee793d0a` (`run-523oqg1p`) matched all 111 populated frames across
the four configurations, with zero differing pixels and zero Vulkan validation errors.

The synchronized 16-layer phase sweep at `ee793d0a` (`run-zh81kowl`) matched 129 of 138 populated
display-list frames. It held one scroll phase across every layer and portal tile in each comparison.
Sample 40 at 17,480 ms differed at (419, 170) in the original pose. Sample 108 at 26,796 ms differed
at (446, 125) in the oblique pose, with OpenGL RGB (12, 17, 21) and Vulkan RGB (8, 9, 15).
All nine differing samples and their phases are in the named log. Each pair is in
`run/benchmarks/terrain-pair-9379138494098301583`.

Reproduce with `python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-poses-phase-sweep.init.gradle --warmup 2 --seconds 10`.
Set `RADIANT_PORTAL_PHASES=26796` and `RADIANT_PORTAL_PHASE_STEP=0` to hold the oblique regression phase.

At 26,796 ms, the coordinate-texture layer cycle (`run-ngcdxxq5`) reproduced (446, 125) in layer 14
in samples 63 and 79. OpenGL RGB was (10, 24, 228) and Vulkan RGB was (10, 23, 228). The same
run found two row differences in layer 1 in the original pose, one row difference in layer 2, and
one column difference in layer 9 in the oblique pose. The captures are in
`run/benchmarks/terrain-pair-7622649108125210788`. Use the fixed-phase environment and run
`python renderer-port/tools/terrain_parity.py run --mode list --init-script renderer-port/local/parity/fixtures/end-portal-poses-layer-cycle.init.gradle --warmup 2 --seconds 6`.

In the layer 14 vertex replay (`run-o4bc2k2g`), all 1,068 eligible unclipped quad feedback records had
identical S, T and Q bits at all four vertices. Replaying those bits left the original layer 14
texel difference in 25 of 54 populated frames. At (446, 125) in the oblique pose, the fragment
probes measured low 24 bits of T as `0xedb43d` on OpenGL and `0xedb43a` on Vulkan
(`run-59cx65ui`). Both Q values were `0x9e7828` (`run-oxdeemf8`). Projected T/Q was
`0xc00000` on OpenGL and `0xbffffe` on Vulkan (`run-awzz6gxx`). Rotating the Vulkan vertices after
coordinate generation to match the OpenGL feedback diagonal increased differences to 196 pixels
across 46 populated frames (`run-rsizqtbc`).

With the same fixed-phase environment, use `end-portal-poses-layer-14-replay.init.gradle` for
feedback. Use `end-portal-poses-layer-14-fragment-t.init.gradle`, `end-portal-poses-layer-14-fragment-q.init.gradle`
or `end-portal-poses-layer-14-fragment-row.init.gradle` for the fragment probes.

At (446, 125), the inverse clip W probe matched across all 47 populated frames (`run-y8lelaw9`).
Use `end-portal-poses-layer-14-fragment-inverse-w.init.gradle` at 26,796 ms. Interpolating vertex
STQ divided by clip W with `noperspective` left 22 differing pixels (`run-6m3m1z4h`). Using
`textureProjLod` left 24 (`run-c5sdq4ku`). Each run retained the layer 14 texel mismatch.

Both cyclic permutations of the existing Vulkan triangles left the layer 14 difference
(`run-2__lyyvb`, `run-6h7yav5d`). The explicit paired clip-position sum and the fused
clip-position sum both left it (`run-77gv8hnl`, `run-srjtn6qz`). Carrying projective Q as the
fourth component of a vec4 varying also left it (`run-l8xumsun`). All are ignored fixtures
named `end-portal-poses-layer-14-*.init.gradle`. Use the fixed phase to compare interpolation
planes at neighboring pixels before another production change.

At `fa5a8fab`, the 5×5 fragment T probe at 26,796 ms (`run-xk8veyc1`) reproduced the
oblique layer 14 difference at (446, 125). In sample 49, the five pixels at y=123
matched. OpenGL T exceeded Vulkan T by three float steps throughout rows 124 and 125.
The offsets across rows 126 and 127 were two or three and two steps, respectively.
The center still read `0xedb43d` on OpenGL and `0xedb43a` on Vulkan. Captures are in
`run/benchmarks/terrain-pair-8784881920183920050`.

Use the fixed-phase command above with `end-portal-poses-layer-14-fragment-t-neighbors.init.gradle`
to reproduce. Extend the existing Q and inverse clip W probes to the same rectangle and
identify the covering triangles before comparing their interpolation planes.

At frozen phase 26,796 ms, the matching 5×5 Q and inverse clip W probes passed 76/76
and 70/70 populated display-list frames, respectively, with zero Vulkan validation errors.
Use `end-portal-poses-layer-14-fragment-q-neighbors.init.gradle` (`run-nqunxlhk`) and
`end-portal-poses-layer-14-fragment-inverse-w-neighbors.init.gradle` (`run-1m31pgwt`).

Testing pixel centers against the unclipped feedback triangles in `run-o4bc2k2g` identifies
two covering quads in the rectangle. In OpenGL window coordinates, the quad at the changed
pixel is approximately V0=(489.777, 334.584), V1=(502.164, 352.028), V2=(435.531, 356.871),
V3=(410.064, 341.783). At PNG (446, 125), the pixel center is (446.5, 354.5) in OpenGL
window coordinates. OpenGL covers it with slots 0/1/2, and Vulkan's index pattern covers it
with 1/2/3. The neighboring quad covers y=123 throughout the rectangle. For y=124–127
Vulkan uses slots 1/2/3 throughout. OpenGL uses 0/1/2 except at x=444–445 on y=127,
where it uses 0/2/3. Next, calculate the perspective T plane for the covering triangles from
the feedback vertices and compare predicted steps against the 5×5 T captures before trying
another index or shader change.

Run `python renderer-port/local/parity/fixtures/end-portal-layer14-t-planes.py` to
reconstruct the two perspective T planes. The script uses sample 49 of the T probe,
OpenGL feedback window coordinates, clip W reconstructed from the logged modelview,
and the two index patterns. The predicted OpenGL–Vulkan difference is at most one
float step throughout the rectangle, with the opposite sign at (446, 125).
At the center the predicted low bits are `0xedb3af` and `0xedb3b0`, while the captures
read `0xedb43d` and `0xedb43a`. The topology-only prediction leaves both a common
offset and the captured backend difference unexplained.

The script also reconstructs the screen-linear numerator with inverse W from the
matching 5×5 probe. In the center, OpenGL minus Vulkan T/W is approximately
−1.26×10⁻⁹ in the captures and +1.84×10⁻¹⁰ in the analytical planes. Across the
central quad, the measured difference is approximately −0.85×10⁻⁹ to −1.28×10⁻⁹.
Next, measure Vulkan's actual shader clip vertices for the covering quad and
compare the rasterizer plane setup with the matching OpenGL feedback record before
testing a position or interpolation change.

`end-portal-poses-layer-14-clip-vertices.init.gradle` at 26,796 ms draws Vulkan diagnostic
points after computing the production vertex shader clip vector. The three rows of points
encode the low 24 float bits of clip X, Y and W for the four selected corners. Use the
same fixed-phase display-list command. `run-699i1bi_` deliberately differs because the
Vulkan points replace the surface and the OpenGL T probe still draws the rectangle.
It reported zero Vulkan validation errors. Use Vulkan sample 49 in
`run/benchmarks/terrain-pair-7638793533760461987`. Across the four vertices, converting
the measured clip positions to window coordinates differs from feedback by less than
0.000008 pixels per axis. The unsnapped plane using the measured clip positions still
predicts a four-step offset at the center with the opposite sign to the captures.
Run `end-portal-layer14-measured-clip-planes.py` to reproduce the calculation.

`end-portal-layer14-subpixel-grid.py` compares the 18 pixels with consistent triangle
coverage on the central quad. Rounding window vertices to the nearest 1/256 pixel reduced
the Vulkan plane's largest error from 204 float steps to 7. For OpenGL, the same rounding
with the feedback triangle 0/1/2 left a maximum error of 280 steps. Using triangle
1/2/3 with the same grid reduced the largest error to 10. This suggests the feedback
decomposition can differ from rasterization. Next, compare a fixture that explicitly
submits OpenGL triangles 0/1/3 and 1/2/3 against the original quad at the same phase and
rectangle, then isolate the residual interpolation arithmetic.

At 26,796 ms, the layer 14 T probe reproduced the quad's entire 5×5 OpenGL
rectangle with explicit triangles 0/1/3 and 1/2/3. Use
`end-portal-poses-layer-14-explicit-triangles.init.gradle` with
`RADIANT_PORTAL_GL_TRIANGLES=0` for quads or `1` for triangles, the fixed phase
variables, and `--mode list --warmup 2 --seconds 6`. Only the OpenGL comparison
draw uses the switch. The Vulkan submission uses the same quad vertices in both runs.
Quad sample 49 (`run-yheon29j`, `run/benchmarks/terrain-pair-14729429837585884409`)
and triangle sample 59 (`run-2mg1v72n`, `run/benchmarks/terrain-pair-4688199513789472496`)
agree at all 25 pixels within each backend. At (446, 125), OpenGL still encodes
`0xedb43d` and Vulkan `0xedb43a`. Both runs reported zero Vulkan validation errors.
The explicit split reproduces the quad output in this rectangle. Next, use the same
explicit split to compare the OpenGL and Vulkan inverse-W probes alongside T to
locate the residual in the perspective numerator or reciprocal.

The explicit-triangle inverse-W variant
`end-portal-poses-layer-14-explicit-triangles-inverse-w.init.gradle` matched all
80 populated display-list frames at the same phase (`run-wkdk74j5`, zero Vulkan
validation errors). The oblique pose at (446, 125) encodes `0x66de08` in both
backends in sample 46 of `run/benchmarks/terrain-pair-2980593920310115097`. This
also matches the earlier quad inverse-W capture. The three-step T difference
persists with matching inverse W, placing the residual in the T interpolation path.
Next, compare the measured T/W gradient across the explicit triangle with a plane
built from per-vertex T/W on the observed subpixel grid, including its evaluation
origin and rounding.

The local `end-portal-layer14-explicit-gradient.py` reconstructs T/W from
explicit-triangle T sample 59 and inverse-W sample 46 above. Across 18 pixels
in triangle 1/2/3, the fitted X and Y gradients differ from the 1/256-pixel
per-vertex plane by at most 2.85×10⁻¹⁰ per pixel. At (446, 125), the sampled
T/W is below the plane by 3.03×10⁻⁹ in OpenGL and 1.67×10⁻⁹ in Vulkan.
Float rounding of captured T and inverse W contributes at most 4.27×10⁻¹⁰
there under round-to-nearest. Rounding the vertex T/W products to float
still leaves offsets of −2.72×10⁻⁹ and −1.46×10⁻⁹. Quantizing the plane
coefficients at the window origin, triangle vertex or sample center and
rounding the final result also leaves a residual. The Vulkan plane uses
measured clip positions and assumes OpenGL feedback T at each vertex.
Next, measure the actual Vulkan vertex T and rebuild the plane from the
captured Vulkan inputs before testing rasterizer arithmetic.

At 26,796 ms, `end-portal-poses-layer-14-vertex-t.init.gradle` adds vertex T
to the point probe. Sample 55 of
`run/benchmarks/terrain-pair-1277999302346954511` (`run-1sa81cl8`) reproduces
the earlier clip X, Y and W bits at all four corners. The T probe reads
`3bb78ec4`, `3ca9d345`, `bd23795e` and `bd61712a` in mesh order. The middle
two values differ from OpenGL feedback by two float steps.
`end-portal-layer14-measured-t-gradient.py` rebuilds the 1/256-pixel
explicit-triangle plane with those values. At (446, 125) the Vulkan T/W
residual drops from −1.67×10⁻⁹ to −3.48×10⁻¹⁰, within the 4.26×10⁻¹⁰
capture rounding bound. Rounding each vertex product gives a residual of
−5.49×10⁻¹¹ at the same pixel.

The combined point and feedback fixture
`end-portal-poses-layer-14-vertex-t-feedback.init.gradle` reproduces the
point values in sample 49 of `run/benchmarks/terrain-pair-1182623356719679996`
(`run-_3iqajff`). In this same run, all 180 matching oblique feedback records
agree with the CPU submission at all four T vertices with the OpenGL
fragment program bound or unbound. The two differing point values therefore
need to be reconciled with the CPU submission before using them to change the
production path. Both runs used list mode with `--warmup 2 --seconds 6`,
`RADIANT_PORTAL_PHASES=26796`, and `RADIANT_PORTAL_PHASE_STEP=0`, and reported
zero Vulkan validation errors.

The `end-portal-poses-layer-14-vertex-t-uint.init.gradle` run
(`run-9l0at_7w`, zero Vulkan validation errors) converts T to integer bits in
the vertex shader and passes a flat uint to the point fragment shader.
Sample 48 of `run/benchmarks/terrain-pair-872614170203367712` retains all
four encoded values. Next, use raw Vulkan readback to compare the uploaded
vertex words and shader input bits independently of the point color.

At 26,796 ms, `end-portal-layer-14-raw-vertex-t.init.gradle` separates
points from neighboring tiles by checking the mesh slot as well as the
projected position. In sample 48 of
`run/benchmarks/terrain-pair-11291358030607032199` (`run-lj61asy7`),
the covering quad gives `3bb78ec4`, `3ca9d347`, `bd23795c`, and
`bd61712a` in mesh order. OpenGL feedback, CPU submission, the mapped
vertex buffer, and the raw Vulkan readback of both float and integer vertex
attributes agree. The neighboring tile writes `3ca9d345` and `bd23795e`
from slots 0 and 3 at the same positions as the covering quad's slots 1 and 2.
Those writes replaced the covering quad's points in the earlier probe.

Use `RADIANT_PORTAL_PHASES=26796`, `RADIANT_PORTAL_PHASE_STEP=0`, and
`--mode list --warmup 2 --seconds 6`. The run reported zero Vulkan
validation errors. Its 33 of 69 exact frames include frames outside the
oblique pose. The differing frames compare diagnostic points against the
OpenGL fragment probe.

`end-portal-layer14-isolated-t-gradient.py` uses the isolated points to
rebuild the 1/256-pixel planes. At (446, 125), the captured T/W falls
3.03×10⁻⁹ below the OpenGL plane and 1.67×10⁻⁹ below the Vulkan plane.
Both residuals exceed the 4.26×10⁻¹⁰ capture rounding bound. The earlier
smaller Vulkan residual used the neighboring tile's values. Measure the
interpolation weights in triangle 1/2/3 to distinguish plane evaluation
from rounding in the per-vertex T/W products.

At the same phase, `end-portal-layer-14-barycentric-weights.init.gradle`
sets each of the three texture coordinate channels to one at one vertex
of triangle 1/2/3 and zero at the other two. The fragment probe reads one
channel per frame. With `RADIANT_PORTAL_GL_TRIANGLES=1`, all 79 populated
display-list frames matched (`run-3ic3yaiy`, zero Vulkan validation errors).
At (446, 125), samples 64–66 in
`run/benchmarks/terrain-pair-177914582496029240` give
`3e53c45b`, `3f2f314d`, and `3ddeece0` in both backends.

`end-portal-layer14-barycentric-weights.py` applies the measured weights
to the isolated vertex T values. The double-precision sum rounds to
`0xbcedb438`. Float sums and fused variants give `0xbcedb438` or
`0xbcedb439`. Adding the two weighted differences to vertex 1's T
with separate float rounding reproduces Vulkan's `0xbcedb43a` at the center
pixel. The OpenGL value `0xbcedb43d` remains outside the tested arithmetic.
Next, compare the screen-linear T/W plane for the original attribute
and for vertex differences anchored at slot 1 across the oblique triangle.

`end-portal-layer-14-anchored-t-plane.init.gradle` rotates between
the original OpenGL texgen draw, replay of the same vertex T values
with an identity texture matrix, and replay after subtracting slot 1's
T from each vertex on both backends. The fragment probe multiplies the
interpolated value by fragment inverse W. Use the same fixed phase with
`RADIANT_PORTAL_GL_TRIANGLES=1` and `--mode list --warmup 2 --seconds 6`.
`run-6dx1qwek` compared 84 populated frames with zero Vulkan validation
errors.

`end-portal-layer14-anchored-t-plane.py` examines the 18 pixels in
triangle 1/2/3 in `terrain-pair-8815941112534029704`. The original
texgen sample 67 differs by 1–3 float steps across those pixels. At
(446, 125), OpenGL T/W is `0xbbd65e19` and Vulkan T/W is
`0xbbd65e16`. Replay sample 65 gives `0xbbd65e16` on both backends.
Anchored sample 66 gives `0xbc37c299` on both backends. Both replay
modes match across all 18 pixels. Reconstructing T from the anchored
plane and the measured inverse W gives `0xbcedb43a` at the center.
The original OpenGL fragment T is `0xbcedb43d`.

`end-portal-layer-14-texgen-draw-control.init.gradle` adds an immediate
draw with texgen enabled and captures inverse W in each of the four draw
modes. Use the same phase and triangle settings with
`--mode list --warmup 2 --seconds 8`. In `run-0pq5ksv1`, all 18 OpenGL
T/W samples from the immediate texgen draw match the original array
draw. The explicit-coordinate modes still match Vulkan. All four
inverse-W modes agree across both backends and all 18 pixels. In
`terrain-pair-1453433704999462801`, samples 81 and 84 give
`0xbbd65e19` for the OpenGL array and immediate texgen center,
respectively. Sample 90 gives `0xbbd65e16` with explicit coordinates.
The run reported zero Vulkan validation errors.

The discrepancy follows the texgen path at the same inverse W. Next,
rasterize the four covering vertices as OpenGL points with texgen active
and compare fragment T against the feedback and submission words.

Start from `renderer-port/local/parity/fixtures/end-portal-layer-14-texgen-draw-control.init.gradle`
with `RADIANT_PORTAL_PHASES=26796`, `RADIANT_PORTAL_PHASE_STEP=0`, and
`RADIANT_PORTAL_GL_TRIANGLES=1`. Use the covering tile's four corners
near OpenGL window coordinates (489.777, 334.584), (502.164, 352.028),
(435.531, 356.871), and (410.064, 341.783) in mesh order. Draw only
that tile in the point probe to keep the neighboring tiles from writing
at shared corners. The expected feedback and submission T words are
`3bb78ec4`, `3ca9d347`, `bd23795c`, and `bd61712a`.

`end-portal-layer-14-texgen-points.init.gradle` uses point feedback to
select the covering tile by all four window positions before drawing
points. At 26,796 ms in `run-1wstug5a`, sample 59 of
`terrain-pair-5950573108600163730` encodes the original texgen T words
`3bb78ec4`, `3ca9d345`, `bd23795e`, and `bd61712a` in mesh order.
The point feedback agrees with that raster readback. In sample 60, the
identity-matrix draw encodes the submitted words, which agree with the
earlier polygon feedback. Slots 1 and 2 differ by two float steps between
the draws. The point probe isolates the covering tile, including at the
positions shared with its neighbor.

`end-portal-layer-14-raster-t-replay.init.gradle` supplies the two measured
point words for the covering tile in the explicit triangle fixture. In
`run-zp796nf4`, samples 65–68 of `terrain-pair-12491293488850809152`
cover the controls and replay modes. The original texgen and submission
give T words `0xbcedb43d` and `0xbcedb43a` at (446, 125). When Vulkan uses
the measured words, its raw T matches the original OpenGL texgen across
all 18 pixels in the triangle. OpenGL with the same explicit words also
matches across those pixels. Both fixtures used the same fixed phase
and triangle settings with `--mode list --warmup 2 --seconds 6` and reported
zero Vulkan validation errors.

With the saved matrices and Q, rounding the X product before fusing the
Z product and Q translation yields the measured point T at all four
vertices. `end-portal-poses-x-first.init.gradle` applies that order to S
and T in all four slots in every layer, alternating with the existing
order at 26,796 and 17,510 ms. The fixture uses the normal portal
textures and OpenGL quad draw. In `run-655a3d9p`, the X-first variant
matched all 43 populated frames across both poses. At 26,796 ms, the
existing order differed by one pixel in 10 of 21 populated frames, all
at (446, 125), with a maximum channel error of 8. Both orders matched
at 17,510 ms. The display-list run reported zero Vulkan validation errors.

`end-portal-poses-x-first-sweep.init.gradle` keeps the X-first order
and interleaves 26,796 and 17,510 ms with advancing phases in both
camera poses. With all 16 layers and the normal textures, `run-fob6n2d1`
matched 342/342 populated frames across display lists and VBOs with
render regions on and off. It reported zero differing pixels and zero
Vulkan validation errors. The run used `--warmup 2 --seconds 6`.
At `a559d721`, the End portal submission uses that order for both S
and T.
