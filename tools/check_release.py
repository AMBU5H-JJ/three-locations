"""Read-only checks for a signed candidate. Never signs, uploads or publishes."""
import argparse
import hashlib
import os
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
TOOLS = Path(os.environ.get("ANDROID_HOME", Path.home() / "android")) / "build-tools/35.0.0"


def inspect_apk(path):
    def run(tool, *args):
        return subprocess.check_output([str(TOOLS / tool), *args, str(path.resolve())],
                                       text=True, stderr=subprocess.DEVNULL)

    cert = run("apksigner", "verify", "--print-certs")
    fingerprints = re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]{64})$", cert, re.M)
    if len(fingerprints) != 1:
        raise ValueError("Expected one verified signer")
    badging = run("aapt", "dump", "badging")
    match = re.search(r"^package: name='([^']+)' versionCode='(\d+)'", badging, re.M)
    if not match:
        raise ValueError("Missing package metadata")
    debug = "android debug" in cert.lower() or "application-debuggable" in badging
    return match[1], int(match[2]), fingerprints[0].lower(), debug


def check(candidate, trusted, previous, license_file):
    errors = []
    if not license_file.is_file() or not license_file.read_text().strip():
        errors.append("Project LICENSE missing or empty")
    if not trusted or not re.fullmatch("[0-9a-fA-F]{64}", trusted):
        errors.append("Owner-approved certificate SHA-256 required")
    if candidate[3]:
        errors.append("Debug build or debug signing certificate")
    if candidate[0] != "app.threelocations":
        errors.append("Unexpected application ID")
    if trusted and trusted.lower() != candidate[2]:
        errors.append("Candidate signer does not match the approved certificate")
    if previous:
        if previous[3] or previous[0] != candidate[0] or previous[2] != candidate[2]:
            errors.append("Previous package or signing identity incompatible")
        if previous[1] >= candidate[1]:
            errors.append("versionCode must increase")
    return errors


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--cert-sha256", help="Owner-approved certificate digest, 64 hex digits")
    history = parser.add_mutually_exclusive_group(required=True)
    history.add_argument("--previous", type=Path, help="Last official APK")
    history.add_argument("--first-release", action="store_true")
    args = parser.parse_args()
    try:
        candidate = inspect_apk(args.apk)
        previous = inspect_apk(args.previous) if args.previous else None
        errors = check(candidate, args.cert_sha256, previous, ROOT / "LICENSE")
        for error in errors:
            print("BLOCKED - " + error, file=sys.stderr)
        if errors:
            return 1
        print("APK SHA-256", hashlib.sha256(args.apk.read_bytes()).hexdigest())
        print("Static checks passed. Owner approval and device tests still required.")
        return 0
    except (OSError, ValueError, subprocess.CalledProcessError):
        print("BLOCKED - Cannot verify inputs with Android Build Tools 35.0.0", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
