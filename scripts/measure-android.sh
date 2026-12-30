#!/usr/bin/env bash
set -euo pipefail

# Python's standard library keeps frame timestamps as exact integer nanoseconds.
exec python3 - "$@" <<'PY'
import argparse
import csv
import json
import math
import os
import re
import statistics
import subprocess
import time
from pathlib import Path

PACKAGE = "dev.namsyntax.twomornings"
COMPONENT = PACKAGE + "/.MainActivity"

def count(value):
    number = int(value)
    if not 1 <= number <= 30:
        raise argparse.ArgumentTypeError("Choose a count from 1 to 30.")
    return number

parser = argparse.ArgumentParser(
    prog="measure-android.sh",
    description="Measure cold launches and Explore scrolling. Restarts Two Mornings only.",
)
parser.add_argument("serial", help="Explicit serial from adb devices")
parser.add_argument("--starts", type=count, default=5, help="Cold launches (default 5)")
parser.add_argument("--pairs", type=count, default=3, help="Up/down swipe pairs (default 3)")
parser.add_argument("--fallback-hz", type=int, choices=range(1, 241), metavar="HZ",
                    help="Known fixed refresh rate if FrameDeadline is unavailable")
args = parser.parse_args()
if not args.serial.strip() or any(c.isspace() for c in args.serial):
    parser.error("Supply one device serial.")

sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
adb = str(Path(sdk) / "platform-tools" / "adb") if sdk else "adb"

def device(*command):
    try:
        result = subprocess.run(
            [adb, "-s", args.serial, *command], text=True, capture_output=True, timeout=45,
        )
    except FileNotFoundError:
        raise SystemExit("Cannot find adb. Set ANDROID_HOME or put adb on PATH.")
    except subprocess.TimeoutExpired:
        raise SystemExit("The device did not respond within 45 seconds.")
    if result.returncode:
        raise SystemExit(result.stderr.strip() or result.stdout.strip() or "adb failed.")
    return result.stdout.strip()

def shell(*command):
    return device("shell", *command)

def check_focus():
    focus = shell("dumpsys window | grep -m 1 mCurrentFocus || true")
    if COMPONENT not in focus and PACKAGE + "/" + PACKAGE + ".MainActivity" not in focus:
        raise SystemExit("Two Mornings is not the focused app. Unlock the phone and retry.")

def cold_launch():
    result = shell("am", "start", "-S", "-W", "-a", "android.intent.action.MAIN",
                   "-c", "android.intent.category.LAUNCHER", "-n", COMPONENT)
    stats = dict(re.findall(r"^(Status|LaunchState|TotalTime):\s*(\S+)", result, re.M))
    elapsed = stats.get("TotalTime", "")
    if (stats.get("Status") != "ok" or stats.get("LaunchState", "COLD") != "COLD"
            or not elapsed.isdigit() or int(elapsed) <= 0):
        raise SystemExit("No valid cold launch timing returned.\n" + result)
    time.sleep(2)
    check_focus()
    return int(elapsed)

def frame_rows():
    # Column order varies across Android releases. Only parse profile CSV blocks.
    dump = shell("dumpsys", "gfxinfo", PACKAGE, "framestats")
    for block in dump.split("---PROFILEDATA---")[1::2]:
        for row in csv.DictReader(block.strip().splitlines(), skipinitialspace=True):
            try:
                if int(row["Flags"]) != 0:
                    continue
                start = int(row["IntendedVsync"])
                end = int(row["FrameCompleted"])
                deadline = int(row.get("FrameDeadline") or 0)
            except (KeyError, TypeError, ValueError):
                continue
            if 0 < start < end < 2**63 - 1:
                yield start, end, deadline

def percentile(values, fraction):
    return sorted(values)[math.ceil(fraction * len(values)) - 1]

def measure():
    if device("get-state") != "device" or not shell("pm", "path", PACKAGE).startswith("package:"):
        raise SystemExit("Install Two Mornings on the selected device first.")
    sizes = re.findall(r"(?:Physical|Override) size:\s*(\d+)x(\d+)", shell("wm", "size"))
    if not sizes:
        raise SystemExit("Cannot determine display dimensions.")
    width, height = map(int, sizes[-1])
    displays = shell("dumpsys window displays | grep -m 1 'cur=' || true")
    current = re.search(r"\bcur=(\d+)x(\d+)", displays)
    if current:
        width, height = map(int, current.groups())
    if width >= height:
        raise SystemExit("Use a portrait phone with a scrollable Explore list.")

    starts = [cold_launch() for _ in range(args.starts)]
    baseline = list(frame_rows())
    if not baseline:
        raise SystemExit("gfxinfo returned no complete frames for Two Mornings.")
    watermark = max(frame[0] for frame in baseline)
    durations, missed, counted, per_swipe = [], 0, 0, []
    middle, top, bottom = str(width // 2), str(height * 32 // 100), str(height * 73 // 100)
    for y1, y2 in [(bottom, top), (top, bottom)] * args.pairs:
        check_focus()
        shell("input", "swipe", middle, y1, middle, y2, "400")
        time.sleep(0.7)
        # Sample after each swipe so earlier frames do not age out of the ring buffer.
        rows = [frame for frame in frame_rows() if frame[0] > watermark]
        if not rows:
            raise SystemExit("No fresh frames after swipe. Verify the Explore list can scroll.")
        watermark = max(frame[0] for frame in rows)
        per_swipe.append(len(rows))
        for start, end, deadline in rows:
            durations.append((end - start) / 1_000_000)
            if start < deadline < 2**63 - 1:
                missed += end > deadline
                counted += 1
    if not counted and args.fallback_hz:
        missed = sum(duration > 1000 / args.fallback_hz for duration in durations)
        counted = len(durations)
        basis = f"fixed {args.fallback_hz} Hz estimate"
    else:
        basis = "FrameDeadline" if counted else "unavailable"
    version = shell("dumpsys package " + PACKAGE + " | grep -m 1 versionName= || true")
    return {
        "model": shell("getprop", "ro.product.model"),
        "api": shell("getprop", "ro.build.version.sdk"),
        "display_px": [width, height],
        "app_version": version.partition("=")[2],
        "cold_start_ms": starts,
        "cold_start_median_ms": statistics.median(starts),
        "frames_per_swipe": per_swipe,
        "frame_time_median_ms": round(statistics.median(durations), 2),
        "frame_time_p95_ms": round(percentile(durations, 0.95), 2),
        "jank_basis": basis,
        "frames_with_budget": counted,
        "late_frames": missed if counted else None,
        "late_percent": round(missed * 100 / counted, 2) if counted else None,
    }

print(json.dumps(measure(), indent=2))
PY
