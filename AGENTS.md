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

- **Next step.** Port the chat screen input bar through 26.3's `ChatScreen.extractRenderState` and the edit box
  extraction it invokes. Verify the background, input text, caret and selection over the existing chat HUD in all
  four configurations.
- **Last verified renderer commit.** Production `check.py` at `e8a9f1c0` matched 95/95 populated frames
  after the fixture rebuild across all four configurations with zero differing RGB pixels and zero Vulkan validation
  errors (`run-j0icnhps`). The [player inventory effects fixture](renderer-port/docs/history/player-inventory-effects.md)
  matched all 112 populated frames with visible effects, including 20 with an overlapping carried stack and 20 with
  an overlapping slot tooltip.
- **Remaining gap.** With the line-rasterization extension disabled, a selection-outline warmup discrepancy
  and missing floor-level edges on wide world gizmos remain open. The live player fixture matched 144/148 frames.
  The four differing frames contained one-level RGB changes on swords and a sleeve. The earlier
  intermittent world differences remain open and are listed in the [world sweep](renderer-port/docs/history/world-rendering-sweep.md).
  The hotbar decoration fixture also had one VBO frame with one-level RGB differences above the hotbar.
  The initial selected item name production check had a single VBO render-regions frame with one-level
  green differences on 37 first-person hand pixels. Sky shader compilation uses Radiant's shaderc path.
  The short-window overlay message camera sweep had three one-pixel differences outside the message.
  The initial HUD title production check had one differing display-list world pixel while the title was inactive.
  The tab icon pass's hotbar regression had a display-list render-regions frame with one-level green
  differences on 717 first-person hand pixels.
  The slot fixture with a mouse-following preview had one display-list render-regions frame with two differing
  player preview pixels outside the slot content. The tab and destroy-slot tooltip fixture with a mouse-following
  preview had one display-list render-regions frame with a four-level green difference on one player preview pixel.
  The survival inventory background fixture had three single-pixel differences inside the player preview at the
  same mouse pose, including one coordinate and RGB difference that recurred in two configurations.
  The player inventory effects fixture had one missing VBO preview sleeve pixel with no active effects. It did not
  recur in the VBO rerun.
  Other screen content and backgrounds, later overlays and the remaining frame composition need parity.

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
