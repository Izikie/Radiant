# Radiant renderer port

## Objective

Port the rendering engine from Minecraft 26.3 into Radiant's Minecraft 1.8.9 MCP client. The result should look like
Radiant's original 1.8.9 OpenGL rendering and work like 26.3's engine. Use `26.3.jar` as the reference for how the
renderer works: architecture, render state, pipelines, draw submission, pass order and frame composition. Radiant 1.8.9
OpenGL is the pixel reference, and the finished frame must match it. Keep 26.3's structure and reproduce Radiant's
appearance through the data and state fed into it (geometry, textures, lighting, fog, blend and depth state), not by
reshaping passes to imitate the legacy path. Where a legacy quirk can't be matched that way, make the smallest
adaptation that matches the pixels and record it in that pass's history file. Defer optimizations until parity is
established and the user requests them.

Keep dual rendering. OpenGL presents the full game in the main window. Add each ported pass to the Vulkan comparison
window and compare the same frame. Switch the main window to Vulkan only after the complete frame has verified 1:1
parity. Preserve OpenGL display lists and VBOs with render regions both on and off. Both backends consume the same
ordered section submissions, including translucent order.

## Resume on modern-renderer

- **Next step.** Port the item hotbar background and selected-slot highlight from
  `GuiIngame.renderTooltip` through 26.3's `Hud.extractItemHotbar` and the `GuiRenderer` submission
  path. Draw them after the crosshair in `GUI before blur` and verify both in all four configurations.
- **Last verified renderer commit.** At `18b3b98d`, the 2D crosshair draws after the camera overlays
  in `GUI before blur` with inverted blending and Radiant's visibility checks. Production `check.py`
  matched 113/113 populated frames after rebuilding without fixture overrides (`run-l6qzhisu`).
  The fixture (`run-_rs9w2cg`) matched 637/637 populated frames, including 419 with the crosshair
  visible during the named phases. Both checks covered all four configurations with zero differing RGB
  pixels and zero Vulkan validation errors.
- **Remaining gap.** `MODEL_BLEND`, `OPAQUE_MODEL` and `LIVING_TRANSLUCENT` remain as native fallback branches
  in `ItemFeatureRenderer`. The default VBO trace at `24a736bb` (`run-ubgzoqg4`) and the nested spawner
  trace at `50006d0c` (`run-vis25t8q`) did not exercise them. The active guardian beam and slime shell
  sequence at `71b431ec` (`run-y_fkayy0`, VBOs) selected RenderPearl for the following models.
  One initial guardian fixture frame (`run-9anl19ad`, display lists with render regions, sample 20)
  differed by one green-channel level on nine target pig pixels. The discrepancy did not recur in
  the same-mode rerun. Its cause remains open.
  In the initial wither-skull production run (`run-dsqtsru4`, display lists, sample 10),
  774 arm pixels differed by one green-channel level
  before terrain appeared. The difference did not recur in the fixtures or production rerun. Its cause remains open.
  In the first fireball production rebuild (`run-tsuk_x8z`, display lists, sample 20),
  1,833 first-person arm pixels differed by one blue-channel level during the block gallery.
  The difference did not recur in the production rerun. Its cause remains open.
  The block selection outline, fishing line and F3 crosshair fallbacks without the line-rasterization extension remain unverified.
  Two-pixel entity gizmos still use a one-pixel Vulkan fallback without that extension.
  One initial banner fixture frame (`run-dfa4wuau`, VBO sample 22) differed by one green-channel level on 135
  standing banner pixels. The difference did not recur in the longer fixture or denser VBO runs.
  Sky shader compilation uses Radiant's shaderc path.
  The item-frame fixture differed by one red-channel level on the same enchanted sword pixel at `7f0663fc`
  (`run-wh1oi4h7`, display lists with render regions, sample 19) and `d6464a70` (`run-o0dqj7_g`, VBOs, sample 43).
  The live-glint VBO rerun matched 52/52 frames. The cause remains open. Other entity and block-entity
  draws, the hotbar and later 2D HUD elements, and remaining frame composition need parity. The initial `living-overlays`
  run also showed a one-level red difference on one hurt warmup frame. One production rerun
  (`run-swdyiwm8`) differed on one block-gallery pixel. The causes remain open.

## Where to look

- Before porting a pass, inspect the corresponding 26.3 implementation in `renderer-port/local/reference/src/`,
  extracted from `renderer-port/local/reference/jars/26.3.jar`. Use `rg --no-ignore-vcs -n` so `.ignore` still excludes
  assets. If the sources are missing, follow the [class map and extraction setup](renderer-port/docs/class-map.md). If
  extraction fails, report what is missing and stop. Don't reconstruct the sources from memory.
- Under `modules/client/src/main/java/`, start with `net/minecraft/client/renderer/RenderGlobal.java` and
  `net/radiant/render/terrain/TerrainDrawSubmitter.java`.
- Backends live in `net/radiant/render/{opengl,vulkan}/*`.
- Never read `Shaders.java`, `RenderGlobal.java` or `EntityRenderer.java` whole. Find the symbol with `rg -n`, then read
  that range with an offset and limit.
- Skip `net/optifine` and `net/minecraft/world/gen/structure` unless the task names them.
- Run Gradle with `-q --console=plain`, capture output to a file and search it for errors or FAILED lines. Never paste
  full logs.

## Comparing renderer passes

- Use the [terrain parity skill](.agents/skills/radiant-terrain-parity/SKILL.md) for background runs, fixtures, pixel
  differences and production rebuilds.
- Run parity comparisons with shader packs, antialiasing and anisotropic filtering off.
- Use the older [vk-blaze3d port](https://github.com/Izikie/Radiant/tree/vk-blaze3d) for ideas only. Its implementation
  may be outdated or inaccurate. Check ideas against `renderer-port/local/reference/src/` and Radiant OpenGL output
  before using them.
- Keep fixture overrides, generated profiles, screenshots and logs in ignored build or run directories.
- When a verified result or user decision changes the next step, update only the next step, last verified renderer
  commit and remaining gap in the resume block. Keep the last verified renderer commit through later workflow-only
  commits.
- Read only the [history index](renderer-port/docs/terrain-parity-history.md) and the relevant pass file. A history
  file over about 8 KB starts with a current-state summary of at most 20 lines. Read that first and use `rg` for
  details. Append new results below it, move superseded probe-by-probe detail to `renderer-port/docs/history/archive/`,
  and update the summary and the index entry when the state changes.
- If a choice would be costly to undo (deleting files, rewriting history, changing script behavior), ask first. For
  anything cheap to redo, pick a default and mention it in the report.

## Git

- Commit subjects use Conventional Commits: `type(scope): imperative summary`, at most 72 characters, no body unless a
  breaking change needs one.
- Types: `feat`, `fix`, `docs`, `chore`, `refactor`. Scopes: `renderer` for port work and parity docs, `workflow` for
  agent tooling and instructions.
- One logical change per commit. Commit verified parity fixes separately, and keep code, history entries and the
  resume-block update in separate commits.
- Never commit the 26.3 JAR, decompiled sources, screenshots or logs. They stay under ignored `renderer-port/local/` or
  build and run directories.
- Don't push, amend pushed commits or rewrite history unless asked. Never stage `.codex/config.toml`.

## Orchestration

- Handle tiny edits directly. When spawning a subagent for other work, set its model and reasoning effort explicitly
  from the task's row in [agent routing](renderer-port/agent-routing.md). Never inherit the lead's model. If the spawn
  can't set the model, or the row names the model you're running, do the work directly.
- Never delegate a Vulkan pass, a parity diagnosis or `check.py`. Delegate only bounded edits with a written brief that
  names files and symbols.
- Start delegated sessions without chat history. Supply the goal, commit hash, paths and symbols, done condition and
  expected short result. Reuse a delegated session only for dependent steps in its assignment.
- Work one pass per session. After the pass is committed, verified and recorded (history file, then resume block), stop.
- After a build, renderer or parity code change, commit and run `python renderer-port/tools/check.py` directly in the
  current session. Run it in the background when other work can proceed. Read only its summary (at most 10 lines).
- On parity FAIL the session that owns the pass searches the named log for the specific error or sample and compares
  matching PNGs. After 3 failed `check.py` rounds on the same pass, stop and report the specific differences and what
  you tried. Don't keep iterating.
- To report a pass as verified, record a `check.py` PASS at the renderer commit being described. When the default
  benchmark does not exercise the pass, also record a same-frame comparison that shows the pass rendering in all four
  configurations. State any checks that could not run, such as the GPU comparison.
- For failed or unexpected results on delegated work, follow the one-time escalation in the routing guide.
