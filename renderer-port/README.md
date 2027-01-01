# Minecraft 26.3 renderer port

Open only what the task needs.

| Need | Location |
| --- | --- |
| Pass history, open gaps, class map | [docs rules](docs/CLAUDE.md) |
| Comparison commands | [terrain parity skill](../.claude/skills/radiant-terrain-parity/SKILL.md) |
| Reference extraction and parity scripts | `tools/` |
| 26.3 JARs and extracted sources | `local/reference/` |
| Current handoff | [Renderer resume](docs/resume.md) |
| Repeatable fixtures | `fixtures/` |
| Local overrides, run logs and old probes | `local/parity/{fixtures,runs,archive}/` |

Git ignores `local/`. Paired screenshots are written to `run/benchmarks/`.

## Tool setup

Use JDK 25 and Python 3.9 or newer. From the repository root, the build-only command is:

```sh
java -jar gradle/wrapper/gradle-wrapper.jar --offline -q --console=plain :client:jar :dev:classes
```

The [terrain parity guide](../.claude/skills/radiant-terrain-parity/SKILL.md) covers graphical checks. Use `rg` for
source searches and the build above for compile checks.

IntelliJ MCP is optional for semantic Java lookup, inspections and refactoring. If IntelliJ serves MCP at
`http://127.0.0.1:64342/stream`, register it in your local Claude Code settings from the repository root:

```sh
claude mcp add --scope local --transport http idea http://127.0.0.1:64342/stream
```
