"""Stage only fixed CI outcomes and outputs from successful, isolated steps."""
import hashlib
import os
from pathlib import Path
import shutil
import tempfile

STAGES = ("privacy", "sdk", "build", "jvm", "emulator")
OUTCOMES = {"success", "failure", "skipped", "cancelled"}
VIEWS = ("start", "result", "edited", "search", "vector-seams", "vector-cached",
         "vector-streets", "vector-zoom", "vector-meeting", "driving", "venue")


def stage(build, parent, outcomes):
    out = Path(tempfile.mkdtemp(prefix="android-", dir=parent))
    states = {key: outcomes[key] if outcomes.get(key) in OUTCOMES else "unknown"
              for key in STAGES}
    lines = [f"{key} {state}" for key, state in states.items()]
    files = []
    if all(states[key] == "success" for key in ("privacy", "sdk", "build")):
        files.append("three-locations.apk")
        if states["jvm"] == "success":
            files.extend(f"jvm-{name}.png" for name in VIEWS)
    for name in files:
        src = build / name
        if build.is_symlink() or src.is_symlink() or not src.is_file():
            raise ValueError("Missing or unsafe build output")
        shutil.copyfile(src, out / name)
        if name.endswith(".apk"):
            lines.append("debug-apk-sha256 " + hashlib.sha256((out / name).read_bytes()).hexdigest())
    (out / "run.log").write_text("\n".join(lines) + "\n", encoding="ascii")
    return out


if __name__ == "__main__":
    folder = stage(Path("build"), os.environ["RUNNER_TEMP"],
                   {key: os.environ.get(key.upper() + "_RESULT") for key in STAGES})
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        print("folder=" + str(folder), file=output)
