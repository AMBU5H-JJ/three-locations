"""Exercise the artifact boundary and emulator error handling without a device."""
from contextlib import redirect_stderr, redirect_stdout
from io import StringIO
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch
import zipfile

import ui
from tools.ci_artifacts import STAGES, VIEWS, stage

MARKER = "PRIVATE-MOCK-QUERY-809123"


class ArtifactTests(unittest.TestCase):
    def setUp(self):
        temp = TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.build = self.root / "build"
        self.build.mkdir()
        self.states = dict.fromkeys(STAGES, "success")
        self.views = {f"jvm-{name}.png" for name in VIEWS}
        for name in self.views | {"three-locations.apk"}:
            (self.build / name).write_bytes(b"fixture")
        for name in ("debug.keystore", "logcat.log", "ui.log", "run.log", "sdk.log",
                     "build.log", "jvm.log", "failure.png", "jvm-extra.png", "old.apk"):
            (self.build / name).write_text(MARKER)

    def check_archive(self, expected):
        folder = stage(self.build, self.root, self.states)
        path = self.root / "upload.zip"
        with zipfile.ZipFile(path, "w") as archive:
            for item in folder.rglob("*"):
                archive.write(item, item.relative_to(folder))
        with zipfile.ZipFile(path) as archive:
            self.assertEqual(set(archive.namelist()), expected | {"run.log"})
            for name in archive.namelist():
                self.assertNotIn(MARKER.encode(), archive.read(name))
            return archive.read("run.log").decode()

    def test_pass_and_emulator_failure(self):
        for state in ("success", "failure", "cancelled"):
            self.states["emulator"] = state
            log = self.check_archive(self.views | {"three-locations.apk"})
            self.assertIn("emulator " + state, log)
            self.assertIn("debug-apk-sha256 ", log)

    def test_failed_or_skipped_steps_never_publish_stale_outputs(self):
        for step in ("jvm", "build", "sdk", "privacy"):
            self.states[step] = "failure"
            self.assertIn(step + " failure", self.check_archive(
                {"three-locations.apk"} if step == "jvm" else set()))
            self.states[step] = "skipped"
        self.states["emulator"] = MARKER
        self.assertIn("emulator unknown", self.check_archive(set()))

    def test_symlink_rejected(self):
        path = self.build / "jvm-start.png"
        path.unlink()
        path.symlink_to("logcat.log")
        with self.assertRaises(ValueError):
            stage(self.build, self.root, self.states)

    def test_upload_uses_only_staged_files(self):
        workflow = Path(".github/workflows/android.yml").read_text()
        self.assertIn('path: ${{ steps.stage.outputs.folder }}', workflow)
        self.assertNotIn("build/*", workflow)
        self.assertNotIn("tee build/", workflow)


class EmulatorPrivacyTests(unittest.TestCase):
    def test_ui_failure_does_not_echo_device_data(self):
        output = StringIO()
        with patch.object(ui, "run", side_effect=RuntimeError(MARKER)), \
             patch.object(ui, "adb") as adb, redirect_stderr(output), redirect_stdout(output):
            self.assertEqual(ui.main(), 1)
            adb.assert_not_called()
        self.assertEqual(output.getvalue(), "UI test failed\n")

    def test_bad_xml_is_removed_without_dumping_screen_or_logs(self):
        with patch.object(ui, "adb", side_effect=[b"", MARKER.encode(), b""]) as adb:
            with self.assertRaises(ui.ET.ParseError):
                ui.hierarchy()
            calls = [c.args for c in adb.call_args_list]
            self.assertEqual(calls[0][:3], ("shell", "uiautomator", "dump"))
            self.assertTrue(calls[0][-1].startswith("/data/local/tmp/three-"))
            self.assertEqual(calls[1], ("exec-out", "cat", calls[0][-1]))
            self.assertEqual(calls[2], ("shell", "rm", "-f", calls[0][-1]))

    def test_physical_device_is_rejected_before_install(self):
        with patch.object(ui, "adb", return_value=b"0") as adb:
            with self.assertRaises(RuntimeError):
                ui.run()
            adb.assert_called_once_with("shell", "getprop", "ro.kernel.qemu")
