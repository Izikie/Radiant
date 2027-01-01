"""PreToolUse hook: block whole or oversized reads of the largest files."""

import json
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
JAVA = "modules/client/src/main/java/"
LARGE = {
    JAVA + "net/optifine/shaders/Shaders.java",
    JAVA + "net/minecraft/client/renderer/RenderGlobal.java",
    JAVA + "net/minecraft/client/renderer/EntityRenderer.java",
    JAVA + "net/radiant/render/vulkan/VulkanTerrainPreview.java",
    JAVA + "net/radiant/render/vulkan/ItemFeatureRenderer.java",
    "renderer-port/local/reference/symbols.md",
}
MAX_LINES = 400


def main():
    try:
        request = json.load(sys.stdin)["tool_input"]
        file_path = ROOT / request["file_path"]
        path = file_path.resolve().relative_to(ROOT).as_posix()
    except (KeyError, OSError, TypeError, ValueError):
        return
    if path not in LARGE:
        return
    limit = request.get("limit")
    if type(limit) is not int or not 1 <= limit <= MAX_LINES:
        print(f"{file_path.name} is too large to read whole. Search for the symbol, then read with an offset "
              f"and a limit of at most {MAX_LINES} lines.", file=sys.stderr)
        sys.exit(2)


if __name__ == "__main__":
    main()
