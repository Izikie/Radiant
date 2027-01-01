"""Download, decompile and index the 26.3 rendering reference in the ignored local directory."""

import argparse
from contextlib import contextmanager
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import tempfile
from urllib.request import urlopen
from zipfile import BadZipFile, ZipFile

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
VINEFLOWER_SHA256 = "1dfcfe974395734fa467ce620661c7623d05ba83670de0529b1fbd63ff548b9d"


def is_render_class(name):
    if not name.endswith(".class"):
        return False
    outer_class = name.removesuffix(".class").split("$", 1)[0]
    return name.startswith(RENDER_PACKAGES) or outer_class in RENDER_CLASSES


def fetch(url):
    with urlopen(url, timeout=60) as response:
        return response.read()


def verify(data, artifact, algorithm, expected):
    actual = hashlib.new(algorithm, data).hexdigest()
    if actual != expected:
        raise ValueError(f"{algorithm} mismatch for {artifact}: expected {expected}, got {actual}")


def ensure_jar(path, get_url, algorithm, expected):
    if path.is_file():
        verify(path.read_bytes(), path, algorithm, expected)
        return
    print(f"Downloading {path.name}")
    url = get_url()
    data = fetch(url)
    verify(data, url, algorithm, expected)
    path.parent.mkdir(parents=True, exist_ok=True)
    partial = path.with_name(path.name + ".part")
    partial.write_bytes(data)
    partial.replace(path)


def client_url():
    versions = json.loads(fetch(VERSION_MANIFEST))["versions"]
    url = next((version["url"] for version in versions if version["id"] == VERSION), None)
    if url is None:
        raise ValueError(f"version {VERSION} is not in {VERSION_MANIFEST}")
    return json.loads(fetch(url))["downloads"]["client"]["url"]


@contextmanager
def extraction_lock():
    REFERENCE.mkdir(parents=True, exist_ok=True)
    lock = REFERENCE / ".extract-lock"
    try:
        lock.mkdir()
    except FileExistsError:
        raise ValueError(f"reference is locked by another run or a failed recovery: {lock}") from None
    try:
        yield lock
    finally:
        # Keep backups and the lock in place if restoring the old output failed.
        if not any(lock.iterdir()):
            lock.rmdir()


def publish_outputs(staging, staged_symbols, output, symbols, lock):
    backups = {}
    published = []
    try:
        for destination in (output, symbols):
            if destination.exists():
                backup = lock / destination.name
                destination.replace(backup)
                backups[destination] = backup
        for source, destination in ((staging, output), (staged_symbols, symbols)):
            source.replace(destination)
            published.append((source, destination))
    except OSError:
        for source, destination in reversed(published):
            destination.replace(source)
        for destination, backup in backups.items():
            backup.replace(destination)
        raise
    for backup in backups.values():
        if backup.is_dir():
            shutil.rmtree(backup)
        else:
            backup.unlink()


def create_map(root, output):
    count = write_symbol_map(root, output)
    if not count:
        raise ValueError(f"no Java symbols found under {root}")
    return count


def extract(client, decompiler, staging):
    selected = staging.parent / "render-classes.jar"
    log = REFERENCE / "extract.log"
    with ZipFile(client) as source, ZipFile(selected, "w") as target:
        for name in source.namelist():
            if is_render_class(name):
                target.writestr(name, source.read(name))
    command = ["java", "-jar", str(decompiler.resolve()), "--folder", "--log-level=WARN",
               f"--add-external={client}", str(selected), str(staging)]
    try:
        with log.open("wb") as stream:
            subprocess.run(command, stdout=stream, stderr=subprocess.STDOUT, check=True)
    except subprocess.CalledProcessError as error:
        raise ValueError(f"decompiler exited with status {error.returncode}. See {log}") from error
    if not (staging / "net/minecraft/client/renderer/LevelRenderer.java").is_file():
        raise ValueError(f"LevelRenderer.java was not generated. See {log}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--decompiler", type=Path, help="use an existing Vineflower JAR")
    parser.add_argument("--map-only", action="store_true", help="rebuild symbols.md from existing sources")
    args = parser.parse_args()
    output = REFERENCE / "src"
    symbols = REFERENCE / "symbols.md"
    try:
        with extraction_lock() as lock, tempfile.TemporaryDirectory(dir=REFERENCE) as temporary:
            staged_symbols = Path(temporary) / "symbols.md"
            if args.map_only:
                if not output.is_dir():
                    parser.error(f"missing {output}. Run without --map-only first.")
                count = create_map(output, staged_symbols)
                staged_symbols.replace(symbols)
            else:
                client = REFERENCE / "jars" / f"{VERSION}.jar"
                decompiler = args.decompiler or REFERENCE / "jars" / "vineflower-1.12.0.jar"
                if args.decompiler and not decompiler.is_file():
                    parser.error(f"missing decompiler JAR: {decompiler}")
                ensure_jar(client, client_url, "sha1", CLIENT_SHA1)
                if not args.decompiler:
                    ensure_jar(decompiler, lambda: VINEFLOWER_URL, "sha256", VINEFLOWER_SHA256)
                staging = Path(temporary) / "src"
                staging.mkdir()
                extract(client, decompiler, staging)
                count = create_map(staging, staged_symbols)
                source_count = sum(1 for _ in staging.rglob("*.java"))
                publish_outputs(staging, staged_symbols, output, symbols, lock)
                print(f"Extracted {source_count} Java sources to {output}")
    except (OSError, ValueError, KeyError, BadZipFile) as error:
        parser.error(f"{error}. See renderer-port/docs/class-map.md.")
    print(f"Mapped {count} symbols to {symbols}")


if __name__ == "__main__":
    main()
