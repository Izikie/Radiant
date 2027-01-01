"""Regression checks for reference extraction and Java symbol lookup."""

from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from extract_reference import create_map, ensure_jar, publish_outputs
from symbol_map import symbols


class SymbolMapTest(unittest.TestCase):
    def test_constructor_overloads_and_compact_constructor(self):
        source = """class Plain {
    Plain() {}
    Plain(int value) {}
    void/* comment */run() {}
}
record Record(int value) {
    @Deprecated
    Record {}
}
"""
        self.assertEqual(list(symbols(source)), [
            ("Plain", 1),
            ("Plain.Plain", 2),
            ("Plain.Plain", 3),
            ("Plain.run", 4),
            ("Record", 6),
            ("Record.Record", 8),
        ])


class ExtractionTest(unittest.TestCase):
    def test_rejects_invalid_cached_jar_without_fetching(self):
        with tempfile.TemporaryDirectory() as temporary:
            jar = Path(temporary) / "cached.jar"
            jar.write_bytes(b"invalid")
            with self.assertRaisesRegex(ValueError, "sha256 mismatch"):
                ensure_jar(jar, lambda: self.fail("unexpected download"), "sha256", "0" * 64)
            self.assertEqual(jar.read_bytes(), b"invalid")

    def test_rejects_empty_symbol_map(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            with self.assertRaisesRegex(ValueError, "no Java symbols"):
                create_map(root, root / "symbols.md")

    def test_restores_previous_output_if_publishing_the_map_fails(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            old_tree = root / "src"
            new_tree = root / "staged-src"
            old_map = root / "symbols.md"
            new_map = root / "staged-symbols.md"
            lock = root / "lock"
            for directory in (old_tree, new_tree, lock):
                directory.mkdir()
            (old_tree / "Old.java").touch()
            (new_tree / "Current.java").touch()
            old_map.write_text("old", encoding="utf-8")
            new_map.write_text("current", encoding="utf-8")
            replace = Path.replace

            def replace_with_failure(source, target):
                if source == new_map:
                    raise PermissionError("cannot publish new map")
                return replace(source, target)

            with patch.object(Path, "replace", replace_with_failure):
                with self.assertRaisesRegex(PermissionError, "cannot publish new map"):
                    publish_outputs(new_tree, new_map, old_tree, old_map, lock)

            self.assertEqual(list(old_tree.iterdir()), [old_tree / "Old.java"])
            self.assertEqual(old_map.read_text(encoding="utf-8"), "old")
            self.assertEqual(list(lock.iterdir()), [])


if __name__ == "__main__":
    unittest.main()
