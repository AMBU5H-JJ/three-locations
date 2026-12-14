from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from tools.check_release import check


class ReleaseTests(unittest.TestCase):
    def setUp(self):
        directory = TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.license = Path(directory.name) / "LICENSE"
        self.license.write_text("test fixture")
        self.app = "app.threelocations"
        self.digest = "a" * 64
        self.candidate = (self.app, 8, self.digest, False)

    def test_first_and_upgrade(self):
        for previous in (None, (self.app, 7, self.digest, False)):
            self.assertEqual(check(self.candidate, self.digest.upper(), previous, self.license), [])

    def test_block_wrong_signature_id_debug_or_version(self):
        for old in [(self.app, 7, "b" * 64, False), ("other", 7, self.digest, False),
                    (self.app, 8, self.digest, False), (self.app, 9, self.digest, False),
                    (self.app, 7, self.digest, True)]:
            self.assertTrue(check(self.candidate, self.digest, old, self.license))
        for digest in (None, "abc", "b" * 64):
            self.assertTrue(check(self.candidate, digest, None, self.license))

    def test_block_debug_and_absent_license(self):
        debug = (self.app, 8, self.digest, True)
        self.assertTrue(check(debug, self.digest, None, self.license))
        self.license.write_text("")
        self.assertTrue(check(self.candidate, self.digest, None, self.license))
        self.license.unlink()
        self.assertTrue(check(self.candidate, self.digest, None, self.license))
