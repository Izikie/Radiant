# Worldless Resource Packs

Minecraft 26.3's `PackSelectionScreen` registers a header, two
`TransferableSelectionList` widgets, and a footer. The base screen extracts
the background before the widgets. Each list submits its background,
clipped rows, separators, and scrollbar. Rows submit pack icons,
compatibility fills, transfer controls, and text.

Radiant submits the tiled dirt background to the background stratum and
reuses the Resource Packs content extraction from the in-game port. The
opaque tiled header and footer mask overflowing list rows, and four-pixel
fades span both columns. This legacy list adaptation is documented in
[In-game Resource Packs](resource-packs.md).

## Same-frame comparisons

The 903 × 481 fixture opens Resource Packs through Options on the title
menu. It seeds six packs with distinct icons, including one with an
incompatible format. It checks the initial lists with the built-in Default
pack, a hovered transfer arrow, a pack transferred to Selected while
Available scrolls, and a focused search field filtering to the incompatible
pack with Done hovered. It also checks that Done returns to the originating
Options screen. Shader packs, antialiasing, and anisotropic filtering are off.

Production `check.py` at `102ddb7e` matched 102/102 populated frames across
all four configurations, with zero differing RGB pixels and zero Vulkan
validation errors (`run-c_p3u33g`).

Fixture `run-_vcx7bjr` at `102ddb7e` matched 79/79 populated frames,
including all 16 instrumented Resource Packs frames, with zero differing RGB
pixels and zero Vulkan validation errors.

| Configuration | Exact populated frames | Exact Resource Packs states |
| --- | ---: | ---: |
| Display lists | 20/20 | 4/4 |
| Display lists with render regions | 20/20 | 4/4 |
| VBOs | 20/20 | 4/4 |
| VBOs with render regions | 19/19 | 4/4 |

The post-fixture production rebuild matched 104/104 populated frames with
zero differing RGB pixels and zero Vulkan validation errors (`run-mx3v1oge`).

## Reproduction

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/worldless-resource-packs.init.gradle --seconds 2
python renderer-port/local/parity/fixtures/verify-worldless-resource-packs.py renderer-port/local/parity/runs/run-_vcx7bjr
python renderer-port/tools/check.py
```
