# Standing and wall signs

At `94749800`, Vulkan submits standing and wall sign models and their breaking overlays. The standing sign includes
its post.

The blank-sign fixture (`run-lx116_t9`) matched all 247 populated frames across the four configurations. It exercised
breaking stages 0, 4, and 9 on both signs and clearing the overlays. Display-list captures 16 and 54 in
`run/benchmarks/terrain-pair-15365505138061900586` show both sign models before and during breaking. The production
rebuild and check (`run-hnqur9k_`) matched all 114 populated frames with zero differing pixels and zero Vulkan
validation errors.

Reproduce the fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/sign-models.init.gradle --warmup 2 --seconds 2`.

## Text

At `694e2f33`, Vulkan submits the bitmap and Unicode glyphs and the formatting decorations from the OpenGL font draw.
The text uses the sign's draw transform, culling, alpha test, and a depth test with writes disabled.

The sign-text fixture (`run-j8h4offe`) matched all 88 populated frames across the four configurations. It exercised
standing and wall sign text with bitmap and Unicode glyphs, italic, underlined, and struck-through formatting, and
breaking stages 0, 4, and 9 followed by clearing the overlays. The production rebuild (`run-b37_4u7j`) matched
all 42 populated frames with zero differing pixels and zero Vulkan validation errors.

Reproduce the text fixture with `python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/sign-text.init.gradle --warmup 2 --seconds 2`.

## RenderPearl models and crumbling

In 26.3, standing and wall sign blockstates select baked terrain models. `StandingSignRenderer` extracts the text
transforms, and `AbstractSignRenderer` submits the text. `LevelRenderer.submitBlockDestroyAnimation` submits the
baked model parts for breaking blocks through `submitBreakingBlockModel` with the stage's destroy material.

At `c46bf3f9`, Radiant feeds its 1.8.9 sign mesh, including the post on standing signs, to the RenderPearl model
pipeline. The 1.8.9 sign tile entity also supplies the crack texture and texture matrix, so the same mesh goes
through RenderPearl's block-entity crumbling pipeline with the legacy UVs and depth bias.

Production `check.py` matched all 103 populated frames (`run-kvk2v82a`) and all 40 after rebuilding the
production classes following the fixture (`run-2euc8ric`). The sign-model fixture (`run-gtm5jv4o`) matched
all 240 populated frames. All three runs covered all four terrain configurations with zero differing pixels
and zero Vulkan validation errors.

Paired captures confirm that the cracks change pixels on both boards and the standing post at stages 0, 4,
and 9, and that all three areas return to their baseline pixels after the overlays clear. Samples 16, 28,
40, 52, and 64 cover those phases in `list`. Samples 18, 30, 42, 54, and 66 cover them in `list-regions`
and `vbo`. Samples 16, 28, 40, 52, and 62 cover them in `vbo-regions`.

## RenderPearl text

In 26.3, `AbstractSignRenderer` submits each centered line with its sign pose, light coordinates, and
`POLYGON_OFFSET` display mode. `SubmitNodeCollection` places fully opaque world text with a transparent
background in the solid phase. `TextFeatureRenderer` prepares the glyphs and formatting geometry and stages
their quads for the world-text pipeline.

At `a75d2b61`, RenderPearl draws Radiant's prepared bitmap and Unicode glyph quads with their bound font
textures. A companion untextured pipeline draws the underline and strikethrough quads in captured order.
Both pipelines use the 1.8.9 alpha test, culling, lightmap and fog, and the legacy sign transform with
depth testing enabled, writes disabled, and zero polygon offset.

Production `check.py` matched all 40 populated frames (`run-fcwjzvdk`) and all 41 after rebuilding
production classes following the fixture (`run-m3dgiirm`). The sign-text fixture
(`run-yp_6t75t`) matched all 92 populated frames across the four terrain configurations with zero differing
pixels and zero Vulkan validation errors. The fixture includes bitmap and Unicode glyphs, italic text,
underlines, strikethroughs, and breaking stages 0, 4, and 9. In each configuration, paired captures
6, 10, 16, 20, and 24 cover the baseline, three breaking stages, and cleared overlay. Against the
blank-sign fixture, the baseline and cleared captures show the same 84 text pixels on the wall sign
and 214 on the standing sign.
