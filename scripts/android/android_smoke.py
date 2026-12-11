#!/usr/bin/env python3
"""Launch and capture the isolated AppMarket debug app on an authorized device."""
import argparse
import datetime
import json
import re
import shutil
import struct
import subprocess
import time
from pathlib import Path

PACKAGE = "com.app.market.dotdebug"
COMPONENT = PACKAGE + "/com.app.market.MainActivity"
ROOT = Path(__file__).resolve().parents[2]
PNG = bytes.fromhex("89504e470d0a1a0a")
IEND = bytes.fromhex("0000000049454e44ae426082")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", default=shutil.which("adb"))
    parser.add_argument("--serial", help="required when multiple devices are connected")
    parser.add_argument("--apk", type=Path, help="optional prebuilt isolated debug APK; no build")
    parser.add_argument("--aapt", default=shutil.which("aapt"), help="needed only with --apk")
    parser.add_argument("--restart", action="store_true", help="restart only the isolated debug app")
    parser.add_argument("--wait", type=float, default=3, help="seconds after launch before capture")
    parser.add_argument("--out", type=Path, help="new directory for the PNG and receipt")
    args = parser.parse_args()
    if not args.adb or not 0 <= args.wait <= 30:
        parser.error("ADB is required (--adb or PATH), and --wait must be 0–30 seconds.")
    if args.apk and (not args.apk.is_file() or not args.aapt):
        parser.error("--apk requires a local APK and Android Build Tools aapt (--aapt or PATH).")
    now = datetime.datetime.now(datetime.timezone.utc)
    out = args.out or ROOT / "artifacts" / "android-smoke" / now.strftime("%Y%m%dT%H%M%S%fZ")

    def command(argv, timeout=25):
        result = subprocess.run(argv, capture_output=True, timeout=timeout)
        if result.returncode != 0:
            detail = result.stderr.decode("utf-8", "replace").strip()
            raise ValueError(detail or f"{Path(argv[0]).name} exited with {result.returncode}")
        return result.stdout

    def adb(*argv, timeout=25):
        prefix = [args.adb] + (["-s", args.serial] if args.serial else [])
        return command(prefix + list(argv), timeout)

    def verify_focus():
        window = adb("shell", "dumpsys", "window").decode("utf-8", "replace")
        focused = re.findall(r"mCurrentFocus=Window\{[^\n]*?\bu\d+\s+([^/\s}]+)", window)
        if not focused or set(focused) != {PACKAGE}:
            raise ValueError("Debug app is not the only focused window. Unlock the phone "
                             "and handle any system prompt yourself, then retry.")

    try:
        if adb("get-state").strip() != b"device":
            raise ValueError("Select an authorized device before running the test.")
        if args.apk:
            badging = command([args.aapt, "dump", "badging", str(args.apk)])
            if not re.search(rb"(?m)^package: name='com\.app\.market\.dotdebug'", badging):
                raise ValueError("Refusing to install an APK that is not the isolated debug package.")
            if b"Success" not in adb("install", "-r", str(args.apk.resolve()), timeout=120):
                raise ValueError("Debug APK install was not confirmed.")
        if b"package:" not in adb("shell", "pm", "path", PACKAGE):
            raise ValueError("The isolated debug app is not installed.")
        launch_args = ["shell", "am", "start", "-W"]
        if args.restart:
            launch_args.append("-S")
        launch = adb(*launch_args, "-n", COMPONENT, timeout=40)
        if b"Status: ok" not in launch:
            raise ValueError("Debug activity did not report a successful launch.")
        time.sleep(args.wait)
        verify_focus()
        raw = adb("exec-out", "screencap", "-p")
        verify_focus()
        # Some device wrappers prepend an ASCII warning to the binary stream.
        start = raw.find(PNG, 0, 8192)
        data = raw[start:] if start >= 0 else b""
        if (len(data) < 33 or data[8:16] != bytes.fromhex("0000000d49484452")
                or not data.endswith(IEND)):
            raise ValueError("The device did not return a complete PNG.")
        width, height = struct.unpack(">II", data[16:24])
        if not width or not height:
            raise ValueError("The device returned an empty display size.")
        out.mkdir(parents=True, exist_ok=False)
        (out / "screenshot.png").write_bytes(data)
        result = {
            "package": PACKAGE,
            "captured_at": datetime.datetime.now(datetime.timezone.utc).isoformat(),
            "install_requested": args.apk is not None,
            "restart_requested": args.restart,
            "checks": ["package_present", "activity_started", "foreground", "png"],
            "width": width, "height": height,
        }
        (out / "result.json").write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
        print(out / "screenshot.png")
    except (OSError, ValueError, subprocess.SubprocessError) as error:
        parser.exit(1, f"Android smoke check failed: {error}\n")


if __name__ == "__main__":
    main()
