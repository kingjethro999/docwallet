import importlib.util
import pathlib
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parent.parent
spec = importlib.util.spec_from_file_location(
    "bump", ROOT / "scripts" / "bump_version.py"
)
bump_mod = importlib.util.module_from_spec(spec)
spec.loader.exec_module(bump_mod)


class TestBump(unittest.TestCase):
    def test_zero_to_first_patch(self):
        self.assertEqual(bump_mod.bump("0.0.0"), "0.0.1")

    def test_patch_increments(self):
        self.assertEqual(bump_mod.bump("0.0.1"), "0.0.2")

    def test_patch_9_rolls_to_minor(self):
        self.assertEqual(bump_mod.bump("0.0.9"), "0.1.0")

    def test_minor_9_patch_9(self):
        self.assertEqual(bump_mod.bump("0.9.9"), "0.10.0")

    def test_minor_99_rolls_to_major(self):
        self.assertEqual(bump_mod.bump("0.99.9"), "1.0.0")

    def test_major_rollover(self):
        self.assertEqual(bump_mod.bump("2.99.9"), "3.0.0")

    def test_tenth_commit_is_0_1_0(self):
        v = "0.0.0"
        for _ in range(10):
            v = bump_mod.bump(v)
        self.assertEqual(v, "0.1.0")

    def test_version_code_monotonic(self):
        self.assertEqual(bump_mod.version_code("0.0.1"), 1)
        self.assertEqual(bump_mod.version_code("0.0.9"), 9)
        self.assertEqual(bump_mod.version_code("0.1.0"), 10)
        self.assertEqual(bump_mod.version_code("0.99.9"), 999)
        self.assertEqual(bump_mod.version_code("1.0.0"), 1000)

    def test_sync_version_updates_gradle_file(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = pathlib.Path(tmp)
            app_dir = root / "app"
            app_dir.mkdir(parents=True)
            gradle = app_dir / "build.gradle.kts"
            gradle.write_text(
                "android {\n"
                "    defaultConfig {\n"
                "        versionCode = 1\n"
                '        versionName = "0.1.0"\n'
                "    }\n"
                "}\n",
                encoding="utf-8",
            )
            bump_mod.sync_version(root, "0.2.4")
            updated = gradle.read_text(encoding="utf-8")
            self.assertIn("        versionCode = 24\n", updated)
            self.assertIn('        versionName = "0.2.4"\n', updated)

    def test_invalid(self):
        for bad in ["", "1.2", "a.b.c", "1.2.3.4", "-1.0.0"]:
            with self.assertRaises(ValueError):
                bump_mod.bump(bad)


if __name__ == "__main__":
    unittest.main()
