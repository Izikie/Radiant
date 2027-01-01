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

## Current renderer work

See the [renderer handoff](renderer-port/docs/resume.md) for the next step, last verified commit and remaining gap.

## Finding code

- Before porting a pass, inspect the 26.3 implementation. Find it with
  `rg -n NAME renderer-port/local/reference/symbols.md`, which gives a file and line under
  `renderer-port/local/reference/src/`, then read only that range. Never read `symbols.md` whole. To search inside the
  sources, use `rg --no-ignore-vcs -n PATTERN renderer-port/local/reference/src/`, and never use `--no-ignore-vcs` on the
  whole repository.
- Run `python renderer-port/tools/extract_reference.py` if the reference sources are missing. If only the symbol map
  is missing, add `--map-only`. See the [class map](renderer-port/docs/class-map.md) for failed runs.
- Under `modules/client/src/main/java/`, start with `net/minecraft/client/renderer/RenderGlobal.java` and
  `net/radiant/render/terrain/TerrainDrawSubmitter.java`. Backends are in `net/radiant/render/{opengl,vulkan}/`.
- Use `rg` for text searches and the Gradle build for compile checks. If you connected the optional IntelliJ MCP
  server, use it for semantic Java lookup, rename refactoring and inspections. See the
  [tool setup](renderer-port/README.md#tool-setup).
- Never read `Shaders.java`, `RenderGlobal.java`, `EntityRenderer.java`, `VulkanTerrainPreview.java` or
  `ItemFeatureRenderer.java` whole. Find the symbol, then read that range with an offset and limit.
- Skip `net/optifine` and `net/minecraft/world/gen/structure` unless the task names them.

## Building and comparing

- Use JDK 25 and Python 3.9 or newer. Build without launching the client with
  `java -jar gradle/wrapper/gradle-wrapper.jar --offline -q --console=plain :client:jar :dev:classes`.
  Capture output to an ignored log and search it for errors or FAILED lines.
- Use the [terrain parity guide](.claude/skills/radiant-terrain-parity/SKILL.md) for background runs, fixtures, pixel differences and production rebuilds.
- Compare with shader packs, antialiasing and anisotropic filtering off.
- The [vk-blaze3d port](https://github.com/Izikie/Radiant/tree/vk-blaze3d) is for ideas only and may be wrong. Check
  ideas against the 26.3 sources and Radiant OpenGL output.
- Keep fixture overrides, generated profiles, screenshots and logs in ignored build or run directories.

## Verifying a pass

- Work one pass per session. After it is committed, verified and recorded in the pass history and renderer handoff, stop.
- After a build, renderer or parity code change, commit and run `python renderer-port/tools/check.py` in the main
  session, in the background when other work can proceed. Read only its summary (at most 10 lines).
- On FAIL, search the named log for the specific error or sample and compare matching PNGs, cropped to the differing
  area. After 3 failed rounds on the same pass, stop and report the differences and what you tried.
- Report a pass as verified only with a `check.py` PASS at the commit described. If the default benchmark doesn't
  exercise the pass, also record a same-frame comparison showing it rendering in all four configurations. State any
  checks that could not run, such as the GPU comparison.

## Records

- Update the [renderer handoff](renderer-port/docs/resume.md) when a verified result or user decision changes the
  next step. Keep the last verified renderer commit through later workflow-only commits.
- Open nothing under `renderer-port/docs/` unless the task needs it. Before editing a file there, read
  [the docs rules](renderer-port/docs/CLAUDE.md).

## Clarification

Ask when ambiguity changes the requested scope, the parity target or a decision that is costly to reverse. Use a
reasonable default for reversible implementation details.

## Subagent routing

- Do targeted lookups with `symbols.md`, `rg` or the IDE tools. Use `haiku-explorer` for a broad, independent sweep
  when a short summary would save substantial main-session context.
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
  history file, index entry, open gaps and handoff update go in one docs commit.
- Never commit the 26.3 JAR, decompiled sources, screenshots or logs.
- Don't push, amend pushed commits or rewrite history unless asked. Never stage `.codex/config.toml` or
  `.claude/settings.local.json`.
