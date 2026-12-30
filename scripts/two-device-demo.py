#!/usr/bin/env python3
"""Drive two local debug builds through one booking. All writes go through the app UI."""

import argparse
from contextlib import contextmanager
from http.client import HTTPConnection
import json
import os
from pathlib import Path
import re
import shutil
import signal
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


PACKAGE = "dev.namsyntax.twomornings"
PORT = "tcp:8080"
REFERENCE = "Request ID · "
PENDING = "Pending approval. No room held yet."
OFFLINE = "You’re offline. These details may have changed. Reconnect and refresh before making changes."
LAB = "Use two devices with a shared test server. Demo profiles only."
SDK = os.getenv("ANDROID_HOME") or os.getenv("ANDROID_SDK_ROOT") or Path.home() / "Android/Sdk"
ADB = shutil.which("adb") or str(Path(SDK) / "platform-tools/adb")


def check(condition, message):
    if not condition:
        raise RuntimeError(message)


def read_api(path):
    """Check the demo server directly, independently of the Android cache."""
    connection = HTTPConnection("127.0.0.1", 8080, timeout=10)
    try:
        connection.request("GET", "/v1/" + path, headers={"Authorization": "Bearer demo-guest"})
        response = connection.getresponse()
        check(response.status == 200, f"GET {path}: {response.status}. Start ./server/run-demo.sh first.")
        return json.load(response)
    finally:
        connection.close()


def bounds(node):
    return tuple(map(int, re.findall(r"-?\d+", node.get("bounds"))))


class Phone:
    def __init__(self, serial):
        self.serial = serial
        check(self.adb("shell", "getprop", "ro.kernel.qemu") == "1", f"{serial} is not an AVD")
        check("package:" in self.adb("shell", "pm", "path", PACKAGE), f"Install the debug APK on {serial}")

    def adb(self, *args):
        command = [ADB, "-s", self.serial, *map(str, args)]
        result = subprocess.run(command, capture_output=True, timeout=30, encoding="utf-8")
        check(not result.returncode, f"{self.serial}: {' '.join(command)} failed: {result.stderr.strip()}")
        return result.stdout.strip()

    def mapping(self):
        for row in self.adb("reverse", "--list").splitlines():
            fields = row.split()
            if len(fields) >= 2 and fields[-2] == PORT:
                return fields[-1]
        return None

    @contextmanager
    def connected(self):
        previous = self.mapping()
        check(previous in (None, PORT), f"{self.serial}: port 8080 is in use by another forward")
        if previous is None:
            self.adb("reverse", "--no-rebind", PORT, PORT)
        try:
            yield
        finally:
            if previous is None and self.mapping() == PORT:
                self.adb("reverse", "--remove", PORT)

    @contextmanager
    def disconnected(self):
        self.adb("reverse", "--remove", PORT)
        try:
            yield
        finally:
            self.adb("reverse", "--no-rebind", PORT, PORT)

    def launch(self):
        result = self.adb("shell", "am", "start", "-S", "-W", "-n", PACKAGE + "/.MainActivity")
        check("Status: ok" in result, f"{self.serial}: {result}")

    def snapshot(self):
        raw = self.adb("exec-out", "uiautomator", "dump", "/dev/tty")
        xml, end, _ = raw.partition("</hierarchy>")
        if not end:
            return {}
        root = ET.fromstring(xml + end)
        self.parents = {child: parent for parent in root.iter() for child in parent}
        self.list_area = None
        texts = {}
        for node in root.iter("node"):
            if node.get("package") != PACKAGE:
                continue
            label = node.get("text") or node.get("content-desc")
            if label:
                texts[label] = node  # Dialog actions follow their same-named titles.
            if node.get("scrollable") == "true":
                self.list_area = bounds(node)
        return texts

    def wait(self, *labels, scroll=0, prefix=None):
        """Match visible app labels. Scroll inside the current list, never on the system bars."""
        deadline = time.monotonic() + 20
        while True:
            screen = self.snapshot()
            if all(text in screen for text in labels) and (
                not prefix or any(text.startswith(prefix) for text in screen)
            ):
                return screen
            if time.monotonic() >= deadline:
                names = list(labels) + ([prefix] if prefix else [])
                raise RuntimeError(f"{self.serial}: expected {names}, saw {list(screen)[:16]}")
            if scroll and screen and self.list_area:
                left, top, right, bottom = self.list_area
                x = (left + right) // 2
                first, last = top + (bottom - top) // 5, bottom - (bottom - top) // 5
                start, finish = (last, first) if scroll > 0 else (first, last)
                self.adb("shell", "input", "swipe", x, start, x, finish, 450)

    def enabled(self, node):
        # Compose puts the enabled flag on a button container rather than its text.
        while node is not None:
            if node.get("enabled") == "false":
                return False
            node = self.parents.get(node)
        return True

    def tap_node(self, node):
        check(self.enabled(node), f"{self.serial}: disabled action {node.get('text')}")
        left, top, right, bottom = bounds(node)
        self.adb("shell", "input", "tap", (left + right) // 2, (top + bottom) // 2)

    def tap(self, label, scroll=0):
        self.tap_node(self.wait(label, scroll=scroll)[label])

    def sign_in(self, profile):
        self.launch()
        self.tap("Account")
        screen = self.wait("Your travel profile")
        if LAB not in screen:
            check(any(text.startswith("Try both sides") for text in screen),
                  f"{self.serial}: start in Practice or Local API mode")
            self.tap("Local API", scroll=1)
            self.wait(LAB, scroll=-1)
        self.tap(profile, scroll=1)
        self.wait("SIGNED IN", profile, LAB, scroll=-1)
        print(f"{self.serial} · Local API · {profile}", flush=True)

    def decide(self, reference, action):
        self.wait(reference, "Pine Veranda")
        self.tap(action, scroll=1)
        explanation = "Approval reserves" if action == "Approve" else "Your rooms will be released"
        dialog = self.wait("Go back", action, "Pine Veranda", prefix=explanation)
        self.tap_node(dialog[action])


def inventory(offer):
    nights = offer["nights"]
    rows = read_api(f"calendar?from={nights[0]['date']}&days={len(nights)}")
    stock = {row["date"]: row["remaining"] for row in rows if row["stayId"] == "pine"}
    return [stock[night["date"]] for night in nights]


def journey(guest, host):
    check(read_api("me")["id"] == "demo-guest", "Expected the local demo backend")
    previous = {trip["id"] for trip in read_api("trips")}
    host.sign_in("Pine & Market host")
    guest.sign_in("Traveler")
    guest.tap("Explore")
    guest.tap("Pine Veranda", scroll=1)
    guest.tap("Request to book")
    guest.wait("Review request", "Pine Veranda")
    terms = guest.wait(prefix="I agree to the ", scroll=1)
    guest.tap_node(next(node for label, node in terms.items() if label.startswith("I agree to the ")))
    guest.tap("Send request", scroll=1)
    receipt = guest.wait("Trip details", PENDING, prefix=REFERENCE)
    reference = next(label for label in receipt if label.startswith(REFERENCE))
    trip_id = reference[len(REFERENCE):]
    check(trip_id not in previous, "Refusing to act on a pre-existing request")
    trip = next((item for item in read_api("trips") if item["id"] == trip_id), None)
    check(trip and trip["status"] == "PENDING" and trip["offer"]["stayId"] == "pine",
          f"Missing pending Pine request {trip_id}")
    offer = trip["offer"]
    before = inventory(offer)
    check(before == [night["remaining"] for night in offer["nights"]], "Pending request changed stock")
    print(f"{reference} · pending · available rooms per night {before}", flush=True)

    host.tap("Host")
    host.tap("Refresh")
    host.tap(reference, scroll=1)
    host.wait("Request details", PENDING, reference)
    host.decide(reference, "Approve")
    host.wait("Confirmed", reference, scroll=-1)
    guest.tap("Refresh")
    guest.wait("Confirmed", reference)
    held = inventory(offer)
    check(held == [count - offer["plan"].get("rooms", 1) for count in before],
          f"Unexpected stock after approval: {held}")
    print(f"{reference} · confirmed on both devices · available {held}", flush=True)

    with guest.disconnected():
        guest.launch()
        guest.tap("Trips")
        guest.wait(OFFLINE, "CONFIRMED", reference)
        guest.tap(reference)
        guest.wait(OFFLINE, "Confirmed", reference)
        cancel = guest.wait("Cancel booking", scroll=1)["Cancel booking"]
        check(not guest.enabled(cancel), "Offline receipt still allows cancellation")
        print(f"{reference} · offline after restart · cancellation disabled", flush=True)

    guest.tap("Refresh", scroll=-1)
    online = guest.wait("Confirmed", reference)
    check(OFFLINE not in online, "Guest could not reconnect")
    guest.decide(reference, "Cancel booking")
    guest.wait("Cancelled", reference, scroll=-1)
    host.tap("Refresh", scroll=-1)
    host.wait("Cancelled", reference)
    after = inventory(offer)
    check(after == before, f"Stock was not restored: {after}")
    print(f"{reference} · cancelled on both devices · available {after}", flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--guest", required=True, help="Traveler AVD serial")
    parser.add_argument("--host", required=True, help="Pine & Market host AVD serial")
    args = parser.parse_args()
    if args.guest == args.host or not all(re.fullmatch(r"emulator-[0-9]+", value)
                                        for value in (args.guest, args.host)):
        parser.error("Supply two distinct emulator-NNNN serials.")
    guest, host = Phone(args.guest), Phone(args.host)
    with guest.connected(), host.connected():
        journey(guest, host)


if __name__ == "__main__":
    # Unwind the forwarding context managers on ordinary process termination.
    signal.signal(signal.SIGTERM, signal.default_int_handler)
    try:
        main()
    except KeyboardInterrupt:
        sys.exit("Demo interrupted. Check Trips for a pending or confirmed request.")
    except (OSError, RuntimeError, subprocess.TimeoutExpired, ET.ParseError) as failure:
        sys.exit(f"Demo failed: {failure}")
