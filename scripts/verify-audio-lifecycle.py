#!/usr/bin/env python3
"""Exercise regular debug Home on an unlocked English Pixel with real music already playing.

Developer verification only: supplies no session IDs, attachment authority or native effects.
Build/install first. Complete onboarding and grant actual monitoring access through Home first.
Use conservative listening volume. Each invocation creates a new evidence directory. Crash and
hard-kill scenarios deliberately terminate Bass Noir, so finish other app work before running.
Hard-kill records a blocked result when native processing survives; it never clears its journal.
"""
import argparse
import json
import re
import subprocess
import time
from pathlib import Path
from xml.etree import ElementTree

PACKAGE = "com.developersbreach.bassnoir"


def native_inventory(text):
    """Extract effect evidence only; omit unrelated apps' tracks, devices and power histories."""
    lines = text.splitlines()
    counts = [int(m.group(1)) for line in lines
              if (m := re.match(r"^\s+(\d+) Effect Chains", line))]
    dynamics = []
    session = None
    effect = None
    for index, line in enumerate(lines):
        match = re.match(r"\s+\d+ effects for session (\d+)", line)
        if match:
            session = int(match.group(1))
        match = re.match(r"\s+Effect ID (\d+):", line)
        if match:
            effect = int(match.group(1))
        if "- name: Dynamics Processing" in line:
            block = lines[max(0, index - 10): index + 10]
            flags = next((m for row in block if (m := re.match(
                r"\s*(\d+)\s+([0-9a-fA-F]+)\s+([yn])\s+([yn])\s+([yn])\s+([yn])\s*$", row))), None)
            dynamics.append({"session": session, "effect_id": effect,
                             "enabled": flags.group(5) == "y" if flags else None,
                             "native_lines": block})
    return {"effect_chain_counts": counts, "dynamics": dynamics}


class Device:
    def __init__(self, serial, evidence):
        self.serial = serial
        self.evidence = evidence

    def adb(self, *args):
        return subprocess.run(["adb", "-s", self.serial, *args], check=True,
                              capture_output=True, timeout=40).stdout

    def shell(self, *args):
        return self.adb("shell", *args).decode()

    def home(self):
        self.shell("cmd", "statusbar", "collapse")
        self.shell("am", "start", "-n", PACKAGE + "/.MainActivity")

    def tree(self):
        name = "/data/local/tmp/bass-noir-lifecycle.xml"
        self.shell("rm", "-f", name)
        self.shell("uiautomator", "dump", name)
        return ElementTree.fromstring(self.adb("shell", "cat", name))

    def labels(self):
        return [n.get("text") for n in self.tree().iter("node") if n.get("text")]

    def tap(self, label):
        root = self.tree()
        parents = {child: parent for parent in root.iter() for child in parent}
        matches = [n for n in root.iter("node")
                   if label in (n.get("text"), n.get("content-desc"))]
        if not matches:
            raise RuntimeError("Missing UI control: " + label)
        node = matches[0]
        while node.get("clickable") != "true":
            node = parents[node]
        if node.get("enabled") != "true":
            raise RuntimeError("Disabled UI control: " + label)
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
        self.shell("input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))

    def await_label(self, label, seconds=25):
        until = time.monotonic() + seconds
        while time.monotonic() < until:
            if label in self.labels():
                return
            time.sleep(.5)
        raise RuntimeError("Timed out waiting for " + label)

    def inventory(self):
        return native_inventory(self.shell("dumpsys", "media.audio_flinger"))

    def journal(self):
        files = self.shell("run-as", PACKAGE, "ls", "files").splitlines()
        if "audio-session-uncertain" not in files:
            return None
        return self.shell("run-as", PACKAGE, "cat", "files/audio-session-uncertain").strip()

    def capture(self, name, include_ui=True):
        # Sequential diagnostics are not an atomic Android snapshot. Read UI first so an
        # already-completed recovery cannot be paired with a journal sampled before it.
        result = {}
        if include_ui:
            root = self.tree()
            own = [n for n in root.iter("node") if n.get("package") == PACKAGE]
            if own:
                result["labels"] = [n.get("text") for n in own if n.get("text")]
                (self.evidence / (name + ".png")).write_bytes(self.adb("exec-out", "screencap", "-p"))
            else:
                result["ui_unavailable"] = "Bass Noir is not the foreground window; no screenshot retained"
        result.update(inventory=self.inventory(), journal=self.journal(),
                      execution_foreground="isForeground=true" in
                      self.shell("dumpsys", "activity", "services", PACKAGE))
        self.save(name, result)
        return result

    def save(self, name, result):
        (self.evidence / (name + ".json")).write_text(json.dumps(result, indent=2) + "\n")
        print(name, json.dumps(result), flush=True)

    def logs(self, pid, name):
        log = self.adb("logcat", "-d", "--pid=" + pid, "-s", "BassNoirAudio:D").decode()
        (self.evidence / (name + ".txt")).write_text(log)
        return log

    def cancel_visible_request(self):
        root = self.tree()
        for node in root.iter("node"):
            if node.get("checkable") == "true" and node.get("checked") == "true":
                for child in node.iter("node"):
                    if child.get("text") in ("Awakened", "Waiting", "Awakening", "Interrupted", "Unavailable"):
                        self.tap(child.get("text"))
                        self.await_label("Dormant")
                        return

    def clean(self, result):
        if result["journal"] or result["inventory"]["dynamics"] or result["execution_foreground"]:
            raise RuntimeError("Cleanup not confirmed; evidence/journal preserved")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--evidence", type=Path, required=True)
    parser.add_argument("--scenario", required=True, choices=(
        "regular", "fatal-crash", "hard-kill", "background", "interruption", "task-removal"))
    parser.add_argument("--seconds", type=int, default=180, help="Background duration; samples every 10 seconds")
    args = parser.parse_args()
    args.evidence.mkdir(parents=True, exist_ok=False)
    device = Device(args.serial, args.evidence)
    result = {"scenario": args.scenario, "result": "incomplete"}
    try:
        if "showing=true" in device.shell("dumpsys", "window", "policy"):
            raise RuntimeError("Unlock the device before UI verification")
        volume = device.shell("cmd", "media_session", "volume", "--stream", "3", "--get")
        match = re.search(r"volume is (\d+) in range \[0\.\.(\d+)\]", volume)
        if not match or int(match.group(1)) > int(match.group(2)) * .2:
            raise RuntimeError("Verify media volume at or below 20% for this listening test; shell setters can be ignored")
        result["observed_volume"] = {"index": int(match.group(1)), "max": int(match.group(2))}
        device.home()
        device.await_label("Dormant")
        device.clean(device.capture("before"))
        pid = device.shell("pidof", PACKAGE).strip()
        if not pid.isdigit():
            raise RuntimeError("Expected one Bass Noir process")
        device.tap("Dormant")
        device.await_label("Awakened")
        active = device.capture("awakened")
        native = active["inventory"]["dynamics"]
        if len(native) != 1 or native[0]["enabled"] is not True or not active["journal"] or not active["execution_foreground"]:
            raise RuntimeError("Real native processing and execution service not established")
        if args.scenario == "regular":
            for cycle in range(2):
                device.tap("Awakened")
                device.await_label("Dormant")
                device.clean(device.capture("dormant_" + str(cycle)))
                if cycle == 0:
                    device.tap("Dormant")
                    device.await_label("Awakened")
        elif args.scenario == "task-removal":
            device.shell("input", "keyevent", "KEYCODE_APP_SWITCH")
            time.sleep(1)
            cards = [n for n in device.tree().iter("node")
                     if n.get("content-desc") in ("BassNoir", "Bass Noir")]
            if len(cards) != 1:
                raise RuntimeError("Recents does not expose exactly one Bass Noir task; no card removed")
            x1, y1, x2, y2 = map(int, re.findall(r"\d+", cards[0].get("bounds")))
            device.shell("input", "swipe", str((x1+x2)//2), str(int(y1+(y2-y1)*.7)),
                         str((x1+x2)//2), str(max(20, y1-150)), "350")
            time.sleep(2)
            device.clean(device.capture("after_task_removal", include_ui=False))
            device.home()
            device.await_label("Dormant")
            device.clean(device.capture("reopened_dormant"))
        elif args.scenario == "interruption":
            device.shell("cmd", "media_session", "dispatch", "pause")
            device.await_label("Interrupted")
            device.clean(device.capture("player_pause_stopped"))
            device.tap("Interrupted")
            device.await_label("Dormant")
            device.shell("cmd", "media_session", "dispatch", "play")
            time.sleep(1)
            device.await_label("Dormant")
            device.clean(device.capture("resume_did_not_reactivate"))
            device.tap("Dormant")
            device.await_label("Awakened")
            device.capture("explicit_reactivation")
            device.tap("Awakened")
            device.await_label("Dormant")
            device.clean(device.capture("after_interruption"))
        elif args.scenario == "background":
            if args.seconds < 1:
                raise ValueError("--seconds must be positive")
            device.shell("input", "keyevent", "KEYCODE_HOME")
            start = time.monotonic()
            while time.monotonic() - start < args.seconds:
                time.sleep(min(10, max(.1, args.seconds - (time.monotonic() - start))))
                snapshot = device.capture("background_%03d" % (time.monotonic() - start), include_ui=False)
                if not snapshot["inventory"]["dynamics"] or not snapshot["execution_foreground"]:
                    raise RuntimeError("Processing stopped while backgrounded; inspect native failure evidence")
            device.home()
            device.await_label("Awakened")
            device.tap("Awakened")
            device.await_label("Dormant")
            device.clean(device.capture("after_background"))
        else:
            if args.scenario == "fatal-crash":
                device.shell("am", "crash", PACKAGE)
            else:
                device.shell("run-as", PACKAGE, "kill", "-9", pid)
            time.sleep(2)
            terminated = device.capture("after_termination", include_ui=False)
            log = device.logs(pid, "termination_log")
            device.home()
            if args.scenario == "fatal-crash":
                device.await_label("Dormant")
                device.clean(terminated)
                device.clean(device.capture("reopened"))
                if "event=fatal_exception_cleanup" not in log:
                    raise RuntimeError("Original crash did not execute the tested fatal handler")
            else:
                device.await_label("Interrupted")
                interrupted = device.capture("reopened_interrupted")
                if interrupted["journal"] != active["journal"]:
                    raise RuntimeError("Hard kill lost or changed cleanup uncertainty")
                result.update(result="blocked", reason="Forced termination bypasses cleanup; restart the music player session. No reclaim or journal deletion attempted.")
                return 2
        device.logs(pid, "native_readback")
        result["result"] = "passed"
    except Exception as error:
        result.update(result="failed", error=str(error))
        try:
            device.capture("failure")
            device.cancel_visible_request()
            device.capture("after_failure_cancellation")
        except Exception as cleanup_error:
            result["cleanup_error"] = str(cleanup_error)
        raise
    finally:
        device.save("result", result)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
