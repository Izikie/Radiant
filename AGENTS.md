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

- **Next step.** Resume worldless screen parity. Identify the next reachable unported screen and capture its
  OpenGL output before porting its background and content.
- **Last verified renderer commit.** `790ce067`. Production `check.py` after the cold-start fixture matched
  141/141 populated frames with zero differing RGB pixels and zero Vulkan validation errors (`run-acf_d4fo`). The
  [title phase replay](renderer-port/docs/history/title-panorama.md) matched all 64 title frames and 448
  RGBA snapshots across all four configurations (`run-ulwmq5v3`). The odd-size animated sweep matched
  all 1,024 title frames and 7,168 RGBA snapshots (`run-sm47ehb5`). The
  [live resize comparison](renderer-port/docs/history/title-panorama.md#live-resize) matched all 96 title and loading
  frames across all four configurations, including 32 first frames after resize (`run-932afa7v`). The
  [final-window animated sweep](renderer-port/docs/history/title-panorama.md#animated-window-comparison) matched
  all 4,096 title frames across both sizes and all four configurations. The
  [cold-start sweep](renderer-port/docs/history/title-panorama.md#cold-start-window-comparison) matched all 64
  launches with one title frame per launch (`run-8c3lswuc`).
- **Remaining gap.** The historical intermittent title differences still need a reproduction.
  Unported screen content, backgrounds, and the remaining frame composition still need parity.
  Known pixel differences are in [open gaps](renderer-port/docs/open-gaps.md). Read it only when diagnosing a
  difference or updating it.

## Where to look

- Before porting a pass, inspect the corresponding 26.3 implementation in `renderer-port/local/reference/src/`,
  extracted from `renderer-port/local/reference/jars/26.3.jar`. Search them with
  `rg --no-ignore-vcs -n PATTERN renderer-port/local/reference/src/`. Never use `--no-ignore-vcs` on the whole
  repository. If the sources are missing, follow the [class map and extraction setup](renderer-port/docs/class-map.md).
  If
  extraction fails, report what is missing and stop. Don't reconstruct the sources from memory.
- Under `modules/client/src/main/java/`, start with `net/minecraft/client/renderer/RenderGlobal.java` and
  `net/radiant/render/terrain/TerrainDrawSubmitter.java`.
- Backends live in `net/radiant/render/{opengl,vulkan}/*`.
- When the IntelliJ MCP server is available, use it for Java in `modules/`: `search_symbol` to find
  declarations, `get_symbol_info` for signatures and docs, `rename_refactoring` for renames and
  `lint_files` to check edited files before running Gradle. Use `rg` for plain text and for the 26.3
  reference sources.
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
  commit and remaining gap in the resume block. Record pixel differences in
  [open gaps](renderer-port/docs/open-gaps.md). Keep the last verified renderer commit through later workflow-only
  commits.
- Don't read the whole [history index](renderer-port/docs/terrain-parity-history.md). Search it with `rg -n` for the
  pass, then open that pass file. Keep each new index entry to one short line. A history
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
- One logical change per commit. Commit verified parity fixes separately, and keep code separate from docs. Put a pass's
  history file, index entry, open gaps and resume-block update in one docs commit.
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
  matching PNGs, cropped to the differing area before viewing. After 3 failed `check.py` rounds on the same pass, stop
  and report the specific differences and what
  you tried. Don't keep iterating.
- To report a pass as verified, record a `check.py` PASS at the renderer commit being described. When the default
  benchmark does not exercise the pass, also record a same-frame comparison that shows the pass rendering in all four
  configurations. State any checks that could not run, such as the GPU comparison.
- For failed or unexpected results on delegated work, follow the one-time escalation in the routing guide.
