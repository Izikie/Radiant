# Renderer docs rules

| Need | Open |
| --- | --- |
| Earlier results for a pass | Search `terrain-parity-history.md` for its name, then open that one file |
| A known pixel difference | `open-gaps.md` |
| 26.3 class locations or extraction setup | `class-map.md` |

- Never read the history index or `history/` as a whole.
- Record pixel differences in `open-gaps.md`.
- A new index entry is `- [Title](history/name.md)` and nothing else. Commits and results go in the pass file.
- Run IDs, frame counts, probes and long commands go straight to `history/archive/<pass>-runs.md`. The pass file keeps
  current findings, the verified commit with a one-line result, open issues and how to reproduce.
- A history file over about 8 KB starts with a current-state summary of at most 20 lines. Read that first and search
  for details. Move superseded detail to `history/archive/`.
- Keep `open-gaps.md` to one table row per open difference. Remove a row once it is fixed.
- Update a pass's summary when its state changes.
