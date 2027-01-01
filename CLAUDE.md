# Radiant renderer port

## Objective

Port the Minecraft 26.3 rendering engine into Radiant's 1.8.9 MCP client. The finished frame must match Radiant's
1.8.9 OpenGL output pixel for pixel and work like 26.3's engine.

- `26.3.jar` is the reference for architecture, render state, pipelines, draw submission, pass order and composition.
  Radiant 1.8.9 OpenGL is the pixel reference.
- Keep 26.3's structure. Reproduce Radiant's look through the data and state fed into it (geometry, textures, lighting,
  fog, blend, depth), not by reshaping passes to imitate the legacy path. Where that can't match a legacy quirk, make
  the smallest adaptation that does and record it in that pass's history file.
- Keep dual rendering. OpenGL presents the full game in the main window. Add each ported pass to the Vulkan comparison
  window and compare the same frame. Switch the main window to Vulkan only after the complete frame is verified 1:1.
- Preserve OpenGL display lists and VBOs with render regions both on and off. Both backends consume the same ordered
  section submissions, including translucent order.
- Defer optimizations until parity is established and the user asks for them.

## Resume on modern-renderer

- **Next step.** Replay the other four phase pairs in the
  [fixed front F5 sword replay](renderer-port/docs/history/world-rendering-sweep.md#fixed-front-f5-sword-replay).
  Measure UV and texture sampling in the same fragment shader to check whether all five discrepancies cross
  the same kind of filter rounding threshold before choosing an interpolation correction.
- **Last verified renderer commit.** `5f692439`. Production `check.py` matched 140/140 populated frames
  with zero differing RGB pixels and zero Vulkan validation errors (`run-v8dxw6k8`).
  The [forced-fallback wide gizmo fixture](renderer-port/docs/history/world-rendering-sweep.md#line-rasterization-without-the-extension)
  matched 218/218 populated frames across all four configurations.
- **Remaining gap.** The [live world and pause lifecycle](renderer-port/docs/history/live-window-composition.md)
  matches at the window back buffer. The slab warmup and wide gizmos match with the line-rasterization
  extension disabled. The fixed front F5 replay traced one sword pixel to a first-layer interpolation
  difference across a filter rounding threshold. The separate player model color difference with plain
  swords, broader live gameplay, and intermittent title and world-rendering differences still need verification.
  Known pixel differences are in [open gaps](renderer-port/docs/open-gaps.md). Read it only when diagnosing a
  difference or updating it.

## Finding code

- Before porting a pass, inspect the 26.3 implementation. Find it with
  `rg -n NAME renderer-port/local/reference/symbols.md`, which gives a file and line under
  `renderer-port/local/reference/src/`, then read only that range. Never read `symbols.md` whole. To search inside the
  sources, use `rg --no-ignore-vcs -n PATTERN renderer-port/local/reference/src/`, and never use `--no-ignore-vcs` on the
  whole repository.
- If the sources or symbol map are missing, run `python renderer-port/tools/extract_reference.py` (see
  [class map](renderer-port/docs/class-map.md)). If it fails, report what is missing and stop. Don't reconstruct sources
  from memory.
- Under `modules/client/src/main/java/`, start with `net/minecraft/client/renderer/RenderGlobal.java` and
  `net/radiant/render/terrain/TerrainDrawSubmitter.java`. Backends are in `net/radiant/render/{opengl,vulkan}/`.
- With the `idea` MCP server connected, use it for Java in `modules/`: `search_symbol` for declarations,
  `get_symbol_info` for signatures and docs, `rename_refactoring` for renames, `lint_files` before running Gradle.
  Use Grep for plain text.
- Never read `Shaders.java`, `RenderGlobal.java`, `EntityRenderer.java`, `VulkanTerrainPreview.java` or
  `ItemFeatureRenderer.java` whole. Find the symbol, then read that range with an offset and limit.
- Skip `net/optifine` and `net/minecraft/world/gen/structure` unless the task names them.

## Building and comparing

- Run Gradle with `-q --console=plain`, capture output to a file and search it for errors or FAILED lines. Never paste
  full logs.
- Use the `radiant-terrain-parity` skill for background runs, fixtures, pixel differences and production rebuilds.
- Compare with shader packs, antialiasing and anisotropic filtering off.
- The [vk-blaze3d port](https://github.com/Izikie/Radiant/tree/vk-blaze3d) is for ideas only and may be wrong. Check
  ideas against the 26.3 sources and Radiant OpenGL output.
- Keep fixture overrides, generated profiles, screenshots and logs in ignored build or run directories.

## Verifying a pass

- Work one pass per session. After it is committed, verified and recorded (history file, then resume block), stop.
- After a build, renderer or parity code change, commit and run `python renderer-port/tools/check.py` in the main
  session, in the background when other work can proceed. Read only its summary (at most 10 lines).
- On FAIL, search the named log for the specific error or sample and compare matching PNGs, cropped to the differing
  area. After 3 failed rounds on the same pass, stop and report the differences and what you tried.
- Report a pass as verified only with a `check.py` PASS at the commit described. If the default benchmark doesn't
  exercise the pass, also record a same-frame comparison showing it rendering in all four configurations. State any
  checks that could not run, such as the GPU comparison.

## Records

- When a verified result or user decision changes the next step, update only the next step, last verified renderer
  commit and remaining gap above. Keep that commit through later workflow-only commits.
- Open nothing under `renderer-port/docs/` unless the task needs it. Before editing a file there, read
  [the docs rules](renderer-port/docs/CLAUDE.md).

## Clarification gate

Ask me questions until you're 95% confident you understand what I want, then proceed.

## Subagent routing

- Do lookups yourself with `symbols.md`, Grep or the IDE tools. Use `haiku-explorer` only for a broad sweep that needs
  reading 3 or more files, and have it return only a short summary.
- Never delegate a Vulkan pass, a parity diagnosis or `check.py`. Read files you are about to edit yourself.
- `port-worker` (Sonnet): bounded edits from a written brief. If you are already running Sonnet, do them yourself.
- `port-escalation` (Opus): one retry when delegated work fails or returns something unexpected. Return the outcome.
- Handle tiny edits directly. A brief gives the goal, commit hash, paths and symbols, done condition and a short
  expected result. Reuse a subagent only for dependent steps of its assignment.

## Git

- Commit subjects use Conventional Commits: `type(scope): imperative summary`, at most 72 characters, no body unless a
  breaking change needs one.
- Types: `feat`, `fix`, `docs`, `chore`, `refactor`. Scopes: `renderer` for port work and parity docs, `workflow` for
  agent tooling and instructions.
- One logical change per commit. Commit verified parity fixes separately, and keep code separate from docs. A pass's
  history file, index entry, open gaps and resume-block update go in one docs commit.
- Never commit the 26.3 JAR, decompiled sources, screenshots or logs.
- Don't push, amend pushed commits or rewrite history unless asked. Never stage `.codex/config.toml` or
  `.claude/settings.local.json`.
