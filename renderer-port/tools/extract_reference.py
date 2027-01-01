"""Download, decompile and index the 26.3 rendering reference in the ignored local directory."""

import argparse
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import tempfile
from urllib.request import urlopen
from zipfile import ZipFile

from symbol_map import write_symbol_map


REFERENCE = Path(__file__).resolve().parents[1] / "local" / "reference"
RENDER_PACKAGES = (
    "net/minecraft/client/renderer/",
    "com/mojang/blaze3d/buffers/",
    "com/mojang/blaze3d/framegraph/",
    "com/mojang/blaze3d/pipeline/",
    "com/mojang/blaze3d/platform/",
    "com/mojang/blaze3d/resource/",
    "com/mojang/blaze3d/systems/",
    "com/mojang/blaze3d/vertex/",
    "com/mojang/renderpearl/",
)
RENDER_CLASSES = ("com/mojang/blaze3d/ProjectionType",)
VERSION = "26.3"
CLIENT_SHA1 = "e877b6a07acd633fb3bb475002175cec036e7b87"
VERSION_MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
VINEFLOWER_URL = "https://repo1.maven.org/maven2/org/vineflower/vineflower/1.12.0/vineflower-1.12.0.jar"


def is_render_class(name):
    if not name.endswith(".class"):
        return False
    outer_class = name.removesuffix(".class").split("$", 1)[0]
    return name.startswith(RENDER_PACKAGES) or outer_class in RENDER_CLASSES


def fetch(url):
    with urlopen(url, timeout=60) as response:
        return response.read()


def save_verified(url, path, sha1):
    data = fetch(url)
    actual = hashlib.sha1(data).hexdigest()
    if actual != sha1:
        raise ValueError(f"SHA-1 mismatch for {url}: expected {sha1}, got {actual}")
    path.parent.mkdir(parents=True, exist_ok=True)
    partial = path.with_name(path.name + ".part")
    partial.write_bytes(data)
    partial.replace(path)


def download_client(path):
    versions = json.loads(fetch(VERSION_MANIFEST))["versions"]
    url = next((version["url"] for version in versions if version["id"] == VERSION), None)
    if url is None:
        raise ValueError(f"version {VERSION} is not in {VERSION_MANIFEST}")
    save_verified(json.loads(fetch(url))["downloads"]["client"]["url"], path, CLIENT_SHA1)


def download_decompiler(path):
    save_verified(VINEFLOWER_URL, path, fetch(VINEFLOWER_URL + ".sha1").decode().split()[0])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--decompiler", type=Path, default=REFERENCE / "jars" / "vineflower-1.12.0.jar",
                        help="path to a Vineflower JAR")
    parser.add_argument("--map-only", action="store_true", help="rebuild symbols.md from existing sources")
    args = parser.parse_args()
    output = REFERENCE / "src"
    symbols = REFERENCE / "symbols.md"
    if args.map_only:
        if not output.is_dir():
            parser.error(f"missing {output}. Run without --map-only first.")
        print(f"Mapped {write_symbol_map(output, symbols)} symbols to {symbols}")
        return

    client = REFERENCE / "jars" / "26.3.jar"
    for jar, download in ((client, download_client), (args.decompiler, download_decompiler)):
        if not jar.is_file():
            print(f"Downloading {jar.name}")
            try:
                download(jar)
            except (OSError, ValueError) as error:
                parser.error(f"could not download {jar.name}: {error}. See renderer-port/docs/class-map.md.")

    log = REFERENCE / "extract.log"
    with tempfile.TemporaryDirectory(dir=REFERENCE) as temporary:
        selected = Path(temporary) / "render-classes.jar"
        staging = Path(temporary) / "src"
        staging.mkdir()
        with ZipFile(client) as source, ZipFile(selected, "w") as target:
            for name in source.namelist():
                if is_render_class(name):
                    target.writestr(name, source.read(name))
        command = ["java", "-jar", str(args.decompiler.resolve()), "--folder", "--log-level=WARN",
                   f"--add-external={client}", str(selected), str(staging)]
        with log.open("wb") as stream:
            subprocess.run(command, stdout=stream, stderr=subprocess.STDOUT, check=True)
        count = sum(1 for _ in staging.rglob("*.java"))
        if not (staging / "net/minecraft/client/renderer/LevelRenderer.java").is_file():
            parser.error(f"LevelRenderer.java was not generated. See {log}.")
        shutil.copytree(staging, output, dirs_exist_ok=True)
    print(f"Extracted {count} Java sources to {output}")
    print(f"Mapped {write_symbol_map(output, symbols)} symbols to {symbols}")


if __name__ == "__main__":
    main()
