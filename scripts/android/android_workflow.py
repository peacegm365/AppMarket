#!/usr/bin/env python3
"""Run named, read-only AppMarket UI checks on an authorized Windows/ADB device."""
import argparse
import base64
import datetime as dt
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import struct
import subprocess
import tempfile
import time

from android_smoke import PACKAGE, COMPONENT, ROOT, PNG, IEND

TABS = [
    ("今日", "today"), ("榜单", "rankings"), ("更新", "updates"),
    ("搜索", "search"), ("设置", "settings"),
]


def compact(s):
    return re.sub(r"\s+", "", s).casefold()


def run(argv, timeout=25):
    p = subprocess.run(argv, capture_output=True, timeout=timeout)
    if p.returncode or b"INJECT_EVENTS" in p.stdout + p.stderr:
        if b"INJECT_EVENTS" in p.stdout + p.stderr:
            raise ValueError("This phone rejected simulated taps. Check its input authorization.")
        raise ValueError(f"{Path(argv[0]).name} failed (exit {p.returncode})")
    return p.stdout


class Screen:
    def __init__(self, blob, lines):
        self.blob = blob
        self.w, self.h = struct.unpack(">II", blob[16:24])
        self.lines = [
            (compact(row["text"]),
             min(a["x"] for a in row["words"]),
             min(a["y"] for a in row["words"]),
             max(a["x"] + a["w"] for a in row["words"]),
             max(a["y"] + a["h"] for a in row["words"]))
            for row in lines if row["words"]
        ]

    def match(self, pattern, y0=0, y1=1, x0=0, x1=1):
        return next((r for r in self.lines
                     if y0 <= (r[2] + r[4]) / (2 * self.h) <= y1
                     and x0 <= (r[1] + r[3]) / (2 * self.w) <= x1
                     and re.search(pattern, r[0])), None)

    def title(self, s):
        return self.match("^" + re.escape(compact(s)) + "$", .06, .23, 0, .32)


class Workflow:
    def __init__(self, adb, serial, tmp, out):
        self.adb = [adb, "-s", serial]
        self.tmp, self.out = tmp, out
        self.steps = []
        self.ps = Path(os.environ["WINDIR"]) / "System32/WindowsPowerShell/v1.0/powershell.exe"
        self.ocr = Path(__file__).with_name("ocr-screen.ps1")

    def call(self, *args):
        return run(self.adb + list(args))

    def focus(self):
        windows = self.call("shell", "dumpsys", "window").decode("utf-8", "replace")
        focused = set(re.findall(r"mCurrentFocus=Window\{[^\n]*?\bu\d+\s+([^/\s}]+)", windows))
        if focused != {PACKAGE}:
            raise ValueError("Debug app is not the only focused window; handle any system prompt and retry.")

    def screen(self):
        self.focus()
        raw = self.call("exec-out", "screencap", "-p")
        i = raw.find(PNG, 0, 8192)
        if i < 0 or not raw.endswith(IEND):
            raise ValueError("Invalid device capture.")
        png = raw[i:]
        probe = self.tmp / "probe.png"
        probe.write_bytes(png)
        ocr = run([str(self.ps), "-NoProfile", "-File", str(self.ocr), "-Image", str(probe)])
        self.focus()
        return Screen(png, json.loads(base64.b64decode(ocr.strip(), validate=True)))

    def wait(self, predicate, label, timeout=28):
        until = time.monotonic() + timeout
        while time.monotonic() < until:
            s = self.screen()
            if predicate(s):
                return s
            time.sleep(.4)
        raise ValueError(f"Did not verify {label} before the deadline.")

    def action(self, *seq):
        self.focus()
        self.call("shell", "input", *(str(v) for v in seq))

    def tap(self, bounds):
        _, x1, y1, x2, y2 = bounds
        self.action("tap", (x1 + x2) // 2, (y1 + y2) // 2)

    def start(self):
        b = self.call("shell", "am", "start", "-S", "-W", "-n", COMPONENT)
        if b"Status: ok" not in b:
            raise ValueError("Debug app did not start.")
        return self.wait(lambda s: s.title("今日") or (
            not any(s.title(title) for title, _ in TABS[1:])
            and s.match("iaomi", .16, .24, 0, .3)
            and s.match("^榜单$", .89, .99, .2, .4)
            and s.match("^搜索$", .89, .99, .6, .8)),
            "Today tab after restart")

    def tab(self, label):
        if label == "今日":
            return self.start()
        index = next(i for i, x in enumerate(TABS) if x[0] == label)
        find = lambda s: s.match("^" + re.escape(compact(label)) + "$", .89, .99,
                                 index / 5, (index + 1) / 5)
        current = self.wait(find, f"{label} navigation label")
        self.tap(find(current))
        return self.wait(lambda s: s.title(label), f"{label} page")

    def save(self, name, s):
        name = f"{len(self.steps) + 1:02d}-{name}.png"
        (self.out / name).write_bytes(s.blob)
        self.steps.append({"screenshot": name, "status": "verified",
                           "sha256": hashlib.sha256(s.blob).hexdigest()})
        print(name, flush=True)

    def search(self):
        self.tab("搜索")
        hint = lambda s: s.match("^搜索应用$", .15, .27)
        field = self.wait(hint, "empty search field")
        self.tap(hint(field))
        self.wait(lambda s: s.match("^取消$", .15, .3, .72), "active search field")
        self.action("text", "VLC")
        self.action("keyevent", "66")
        row = lambda s: s.match(r"^vlcforan", .23, .65, .1, .73)
        result = self.wait(lambda s: s.title("搜索") and row(s)
                           and s.match("^videolabs$", .23, .68), "VLC result from Videolabs", 45)
        self.save("search-vlc-results", result)
        self.tap(row(result))
        details = self.wait(lambda s: s.match("^vlcforandroid$", .1, .26)
                            and s.match("^videolabs$", .1, .34)
                            and s.match("^应用介绍$", .47, .83), "VLC metadata and description", 40)
        self.save("search-vlc-details", details)

    def updates(self):
        ready = lambda s: s.title("更新") and s.match(r"应用待更新|全部已是最新|没有可更新", .15, .40)
        busy = lambda s: s.match("^检查更新中", .12, .75)
        self.tab("更新")
        before = self.wait(lambda s: ready(s) and not busy(s), "stable update page", 45)
        self.save("update-check-before", before)
        self.action("swipe", round(before.w*.475), round(before.h*.315),
                    round(before.w*.475), round(before.h*.675), 525)
        progress = self.wait(busy, "update check progress (not cached results)", 30)
        self.save("update-check-progress", progress)
        done = self.wait(lambda s: ready(s) and not busy(s), "update check finished", 60)
        self.save("update-check-result", done)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--adb", default=shutil.which("adb"))
    p.add_argument("--serial")
    p.add_argument("--scenario", choices=["all", "tabs", "search", "update-check"], default="all")
    p.add_argument("--out", type=Path)
    a = p.parse_args()
    if os.name != "nt" or not a.adb:
        p.error("This workflow needs Windows OCR and adb on PATH (or --adb).")
    out = a.out or ROOT / "artifacts" / "android-smoke" / dt.datetime.now(dt.timezone.utc).strftime("%Y%m%dT%H%M%S%fZ")
    out.mkdir(parents=True, exist_ok=False)
    report = {"package": PACKAGE, "scenario": a.scenario, "actual_install_or_update": False,
              "steps": [], "status": "failed"}
    try:
        devices = run([a.adb, "devices"]).decode("utf-8", "replace")
        active = re.findall(r"(?m)^([A-Za-z0-9._:-]+)\s+device\s*$", devices)
        listed = re.findall(r"(?m)^([A-Za-z0-9._:-]+)\s+(?:device|offline|unauthorized)\s*$", devices)
        if a.serial is not None and a.serial not in active or a.serial is None and (len(listed) != 1 or len(active) != 1):
            raise ValueError("Connect or explicitly select a single authorized test device.")
        with tempfile.TemporaryDirectory(prefix="appmarket-ocr-") as tmp:
            ui = Workflow(a.adb, a.serial or active[0], Path(tmp), out)
            report["steps"] = ui.steps
            ui.start()
            if a.scenario in ("tabs", "all"):
                for label, key in TABS:
                    ui.save("tab-" + key, ui.tab(label))
            if a.scenario in ("search", "all"):
                ui.search()
            if a.scenario in ("update-check", "all"):
                if a.scenario == "all":
                    ui.start()  # leave detail before selecting Updates
                ui.updates()
        report["status"] = "passed"
    except (ValueError, OSError, subprocess.SubprocessError) as e:
        report["error"] = str(e)
        print(f"Workflow did not pass: {e}")
        return 1
    finally:
        (out / "result.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
