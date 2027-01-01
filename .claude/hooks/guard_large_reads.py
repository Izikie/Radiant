"""PreToolUse hook: block whole or oversized reads of the largest files."""

import json
import sys

LARGE = {
    "Shaders.java", "RenderGlobal.java", "EntityRenderer.java", "VulkanTerrainPreview.java",
    "ItemFeatureRenderer.java", "symbols.md",
}
MAX_LINES = 400


def main():
    request = json.load(sys.stdin).get("tool_input", {})
    name = str(request.get("file_path", "")).replace("\\", "/").rsplit("/", 1)[-1]
    limit = request.get("limit")
    if name in LARGE and (limit is None or int(limit) > MAX_LINES):
        print(f"{name} is too large to read whole. Search for the symbol, then read with an offset "
              f"and a limit of at most {MAX_LINES} lines.", file=sys.stderr)
        sys.exit(2)


if __name__ == "__main__":
    main()
