# In-game book screen

Minecraft 26.3's `BookViewScreen` and `BookEditScreen` extract the book background separately from page content
and renderable widgets. Radiant submits the legacy parchment to the background stratum and the page indicator,
body, title, author, cursor and controls to screen content. It retains the legacy draw order for inline hover
tooltips and widgets, along with the original atlas coordinates for the parchment and page arrows.

Production `check.py` at `8d782271` matched 107/107 populated frames across all four configurations with zero
differing RGB pixels and zero Vulkan validation errors (`run-tvf2bi3e`).

The fixed-yaw 743×481 fixture matched 162/162 populated frames with zero differing RGB pixels and zero Vulkan
validation errors (`run-adeb9tsc`). Each configuration captured 20 visible book frames, two per state. The
fixture covered a written page, a component hover tooltip, forward and back arrows, two editable pages, signing
with an empty and a populated title, malformed page text and an invalid book tag. It compared the pixels changed
by the book against the main OpenGL framebuffer and checked widget sprites and cursor colors.

```powershell
python renderer-port/tools/terrain_parity.py run --init-script renderer-port/local/parity/fixtures/swarm-book-screen.init.gradle --seconds 3
python renderer-port/local/parity/fixtures/verify-swarm-book-screen.py renderer-port/local/parity/runs/<fixture-run>
```
