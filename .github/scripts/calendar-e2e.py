#!/usr/bin/env python3
"""Exercise the built Android APK on a disposable emulator."""
import os
import re
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET
from pathlib import Path


def adb(*args):
    return subprocess.check_output(["adb", *args], text=True, timeout=45).strip()


def eventually(description, get, expected, seconds=30):
    last = None
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        try:
            last = get()
            if expected(last):
                return last
        except (subprocess.CalledProcessError, ET.ParseError):
            pass
        time.sleep(0.25)
    # The emulator holds only synthetic data: show what it displayed to make a miss readable.
    if isinstance(last, list):
        for n in last:
            if n.get("text") or n.get("content-desc") or n.get("focused") == "true":
                print("screen:", n.get("package"), n.get("resource-id", "").rsplit("/", 1)[-1],
                      repr(n.get("text", "")[:60]), repr(n.get("content-desc", "")[:40]),
                      "focused" if n.get("focused") == "true" else "")
    try:
        print("resumed:", [l.strip() for l in adb("shell", "dumpsys", "activity", "activities").splitlines()
                           if "ResumedActivity" in l][:2])
    except Exception:
        pass
    raise AssertionError(f"Did not observe {description}")


def key(code):
    adb("shell", "input", "keyevent", code)


def tree():
    # Remove the old dump first: when uiautomator cannot get an idle screen it writes
    # nothing, and reading the previous file would report a screen that is gone.
    adb("shell", "rm", "-f", "/sdcard/shomer-e2e.xml")
    out = adb("shell", "uiautomator", "dump", "/sdcard/shomer-e2e.xml")
    if "dumped to" not in out:
        print("uiautomator:", out[:200])
        raise subprocess.CalledProcessError(1, "uiautomator dump", out)
    return list(ET.fromstring(adb("shell", "cat", "/sdcard/shomer-e2e.xml")).iter("node"))


def has_text(nodes, text):
    return any(n.get("text") == text or n.get("content-desc") == text for n in nodes)


def wait_text(text):
    return eventually(text, tree, lambda nodes: has_text(nodes, text))


def active(component):
    return eventually(
        component,
        lambda: adb("shell", "dumpsys", "activity", "activities"),
        lambda state: any(component in line and "ResumedActivity" in line for line in state.splitlines()),
    )


def install(apk_root, package):
    apks = list(Path(apk_root).glob("*.apk"))
    if len(apks) != 1:
        raise AssertionError(f"Expected one emulator APK, found {apks}")
    assert "Success" in adb("install", "-t", str(apks[0]))
    assert "Success" in adb("shell", "pm", "clear", package)
    adb("shell", "wm", "dismiss-keyguard")
    adb("shell", "wm", "size", "240x320")
    adb("shell", "wm", "density", "160")
    # A TCL flip phone types on its keypad and has no on-screen keyboard. On the emulator the
    # soft keyboard covers most of a 240x320 screen and sits in front of the soft keys.
    adb("shell", "settings", "put", "secure", "show_ime_with_hard_keyboard", "0")
    for ime in adb("shell", "ime", "list", "-s").split():
        adb("shell", "ime", "disable", ime)



PACKAGE = "com.shomer.calendar"
ENTRY = PACKAGE + "/.MainActivity"
FIXTURE = "CI local event"


def current_date(nodes):
    # statusTitle is only the weekday, which a one-week D-pad step keeps; statusSub holds the date.
    parts = {}
    for node in nodes:
        for name in ("statusTitle", "statusSub"):
            if node.get("resource-id", "").endswith(":id/" + name):
                parts[name] = node.get("text")
    if not parts.get("statusSub"):
        return None
    return (parts.get("statusTitle"), parts["statusSub"])


def launch():
    output = adb("shell", "am", "start", "-W", "-n", ENTRY)
    assert "Status: ok" in output, output
    active(ENTRY)


def verify_no_private_data_grants():
    report = adb("shell", "dumpsys", "package", PACKAGE)
    for permission in ("READ_CALENDAR", "WRITE_CALENDAR", "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION"):
        assert f"android.permission.{permission}: granted=true" not in report, permission


ZMANIM_AUTHORITY = "com.shomer.calendar.zmanim"
ZMANIM_PERMISSION = "com.shomer.calendar.permission.READ_ZMANIM"


def content_query(path):
    r = subprocess.run(["adb", "shell", "content", "query", "--uri", f"content://{ZMANIM_AUTHORITY}/{path}"],
                       capture_output=True, text=True, timeout=45)
    return (r.stdout + r.stderr).strip()


def verify_zmanim_for_launcher():
    # The launcher's home card reads the calendar's zmanim. Only apps signed like the calendar may read them.
    report = adb("shell", "dumpsys", "package", PACKAGE)
    assert ZMANIM_PERMISSION in report, "zmanim permission not declared"
    perms = adb("shell", "dumpsys", "package", "permissions")
    at = perms.find("Permission [" + ZMANIM_PERMISSION)
    assert at >= 0, "zmanim permission not defined"
    block = perms[at:at + 600]
    assert "prot=signature" in block, block
    denied = content_query("today")
    assert "Permission Denial" in denied or "SecurityException" in denied, denied[:300]
    print("zmanim provider refuses an unsigned reader:", denied.splitlines()[0][:120])

    # Pressing the card opens the calendar's zmanim screen.
    out = adb("shell", "am", "start", "-W", "-a", "com.shomer.calendar.action.ZMANIM", "-p", PACKAGE)
    assert "Status: ok" in out, out
    active(PACKAGE + "/.ZmanimCardActivity")
    key("KEYCODE_BACK")

    # Read the rows the launcher would get (root is a stand-in for the launcher's signature here).
    root = subprocess.run(["adb", "root"], capture_output=True, text=True, timeout=45)
    if "cannot run as root" in (root.stdout + root.stderr):
        print("adb root not available on this image; provider rows not read")
        return
    adb("wait-for-device")
    rows = eventually("zmanim rows as root", lambda: content_query("today"), lambda out: "Row: 0 " in out)
    place = content_query("place")
    print("zmanim today:", rows.splitlines()[:3])
    print("zmanim place:", place[:200])
    assert "key=sunrise" in rows and "key=sunset" in rows, rows[:500]
    assert "place_set=0" in place, place  # fresh install: no place chosen yet


def set_prefs(**values):
    """Write the app's own settings file as root (values: bool, int or string), as its settings screen would."""
    path = f"/data/data/{PACKAGE}/shared_prefs/yc_prefs.xml"
    adb("shell", "am", "force-stop", PACKAGE)
    r = subprocess.run(["adb", "shell", "cat", path], capture_output=True, text=True, timeout=45)
    root = ET.fromstring(r.stdout) if r.returncode == 0 and "<map" in r.stdout else ET.Element("map")
    for name, value in values.items():
        for old in [e for e in root if e.get("name") == name]:
            root.remove(old)
        if isinstance(value, str):
            ET.SubElement(root, "string", name=name).text = value
        else:
            kind = "boolean" if isinstance(value, bool) else "int"
            ET.SubElement(root, kind, name=name, value=str(value).lower())
    local = Path(tempfile.mkdtemp()) / "yc_prefs.xml"
    local.write_bytes(b"<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n" + ET.tostring(root))
    owner = adb("shell", "stat", "-c", "%u", f"/data/data/{PACKAGE}").strip()
    adb("shell", "mkdir", "-p", os.path.dirname(path))
    adb("push", str(local), path)
    adb("shell", "chown", "-R", f"{owner}:{owner}", os.path.dirname(path))
    adb("shell", "restorecon", "-R", os.path.dirname(path))


def shot(name):
    out = Path(os.environ.get("SHOTS", "shots"))
    out.mkdir(parents=True, exist_ok=True)
    data = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=45).stdout
    (out / f"{name}.png").write_bytes(data)


def bounds(node):
    return [int(v) for v in re.findall(r"-?\d+", node.get("bounds"))]


def verify_names_and_times_apart():
    """English and Hebrew zman names, in both layout directions: name and time never touch."""
    if adb("shell", "id", "-u").strip() != "0":
        print("no root: names and times not checked on screen")
        return
    for tag, language in (("en-US", "english"), ("he", "hebrew"), ("yi", "yiddish")):
        for rtl in (True, False):
            set_prefs(app_language=tag, rtl_grid=rtl, zm_24h=True)
            assert f"names_he={0 if tag == 'en-US' else 1}" in content_query("place"), content_query("place")
            adb("shell", "am", "start", "-W", "-a", "com.shomer.calendar.action.ZMANIM", "-p", PACKAGE)
            active(PACKAGE + "/.ZmanimCardActivity")
            nodes = eventually("zman times", tree, lambda ns: any(re.fullmatch(r"\d{1,2}:\d\d", n.get("text", "")) for n in ns))
            rows = 0
            for name, at in zip(nodes, nodes[1:]):
                if not re.fullmatch(r"\d{1,2}:\d\d", at.get("text", "")) or not name.get("text"):
                    continue
                n, t = bounds(name), bounds(at)
                assert n[2] <= t[0] or t[2] <= n[0], (name.get("text"), n, at.get("text"), t)
                rows += 1
            assert rows >= 2, rows
            shot_tag = f"{language}-{'rtl' if rtl else 'ltr'}"
            shot("zmanim-" + shot_tag)
            key("KEYCODE_DPAD_DOWN"); key("KEYCODE_DPAD_DOWN"); key("KEYCODE_DPAD_DOWN")
            time.sleep(1)
            shot("zmanim-down-" + shot_tag)
            adb("shell", "am", "force-stop", PACKAGE)
            launch()
            key("KEYCODE_5")
            active(PACKAGE + "/.DayActivity")
            time.sleep(1)
            shot("day-" + shot_tag)
    print("zman names and times stand apart in all three languages with both grid directions")


LAUNCH = f"-a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n {ENTRY}"
CARD = f"-a com.shomer.calendar.action.ZMANIM -p {PACKAGE} --el date "
TODAY, TOMORROW = 20811, 20812  # 24 and 25 December 2026
WAYS = {
    "icon": f"-f 0x10200000 {LAUNCH}",  # as Shomer Launcher sends it
    "open": f"-f 0x10000000 -p {PACKAGE} {LAUNCH}",  # as an Open button sends it: names the package too
    "card": CARD + str(TODAY),
    "card-tomorrow": CARD + str(TOMORROW),
}


def screens():
    """The calendar's screens, for each task that holds any."""
    found = {}
    for line in adb("shell", "dumpsys", "activity", "activities").splitlines():
        seen = re.search(r"^\s*\* Hist\s+#\d+: ActivityRecord\{\S+ \S+ (\S+)/(\S+) t(\d+)( f\})?", line)
        if seen and seen.group(1) == PACKAGE and not seen.group(4):
            found.setdefault(seen.group(3), []).insert(0, seen.group(2))
    return list(found.values())


def on_top():
    for line in adb("shell", "dumpsys", "activity", "activities").splitlines():
        if "mResumedActivity" in line:
            seen = re.search(r" (\S+)/([^\s}]+)", line)
            return seen.group(2) if seen and seen.group(1) == PACKAGE else "outside"
    return "nothing"


def verify_one_copy(group="all"):
    """By every way in, in many orders: no screen is there twice, and the same few Backs lead out."""
    main, card = ".MainActivity", ".ZmanimCardActivity"
    day, inside = ".DayActivity", ".ZmanimActivity"
    orders = {
        "icon": [main], "open": [main], "card": [card],
        "icon open icon": [main], "open icon open": [main],
        "card icon": [main], "card open": [main], "icon card": [card], "open card": [card],
        "card icon card": [card], "card card card-tomorrow": [card], "card-tomorrow icon open card": [card],
        # the calendar's own zmanim screen stays where it was; the card adds none on top of it
        "icon inside icon": [inside, day, main],
        "icon inside card": [card],
        "icon inside card icon": [inside, day, main],
        "icon inside card open card-tomorrow": [card],
        "card icon inside card open": [inside, day, main],
    }
    cases = list(orders.items())
    if group == "routes-basic":
        cases = cases[:9]
    elif group == "routes-mixed":
        cases = cases[9:]
    elif group != "all":
        raise ValueError("Unknown route group")
    for order, expected in cases:
        adb("shell", "am", "force-stop", PACKAGE)
        for step in order.split():
            if step == "inside":
                key("KEYCODE_5")
                active(PACKAGE + "/" + day)
                zmanim = lambda ns: [n for n in ns if n.get("text") in ("Zmanim", "\u05d6\u05de\u05e0\u05d9\u05dd")]
                left, up, right, down = bounds(zmanim(eventually("the day's Zmanim row", tree, zmanim))[0])
                adb("shell", "input", "tap", str((left + right) // 2), str((up + down) // 2))
                active(PACKAGE + "/" + inside)
                continue
            key("KEYCODE_HOME")
            eventually("the home screen", on_top, lambda top: top == "outside")
            time.sleep(0.5)
            out = adb("shell", "am start " + WAYS[step])
            assert "Error" not in out, out
            eventually(f"{order}: {step} opens the calendar", on_top, lambda top: top not in ("outside", "nothing"))
            time.sleep(1.5)
            if step.startswith("card"):
                wanted = "25" if step == "card-tomorrow" else "24"
                eventually(f"{order}: the card's own day", tree, lambda ns: any(
                    n.get("text", "").count("2026") and re.search(rf"\b{wanted}\b", n.get("text", "")) for n in ns))
        there = screens()
        twice = [name for name in sum(there, []) if sum(there, []).count(name) > 1]
        shot("one-copy-" + order.replace(" ", "-"))
        path = []
        while (top := on_top()) not in ("outside", "nothing") and len(path) < 9:
            path.append(top)
            key("KEYCODE_BACK")
            time.sleep(1)
        print("one copy:", order, "| screens", there, "| Back leaves", path, flush=True)
        assert not twice, (order, there)
        assert path == expected, (order, path, expected)
    print("one copy of every screen, by every way in")


def press_until(code, description, expected, tries=3):
    # A key sent right after launch can reach the emulator before the grid's window has
    # input focus and be dropped; press again only when the screen shows no change.
    for attempt in range(tries):
        key(code)
        try:
            return eventually(description, tree, expected, seconds=6 if attempt < tries - 1 else 30)
        except AssertionError:
            if attempt == tries - 1:
                raise
            focus = [l.strip()[:120] for l in adb("shell", "dumpsys", "window", "windows").splitlines()
                     if "mCurrentFocus" in l]
            print(code, "press", attempt + 1, "showed no change; focus:", focus[:1])


def verify_local_event():
    launch()
    verify_no_private_data_grants()
    initial = current_date(eventually("selected date", tree, current_date))
    press_until("KEYCODE_DPAD_DOWN", "date changes with D-pad",
                lambda nodes: current_date(nodes) not in (None, initial))
    press_until("KEYCODE_DPAD_UP", "D-pad returns to the first date",
                lambda nodes: current_date(nodes) == initial)

    key("KEYCODE_SOFT_RIGHT")
    active(PACKAGE + "/.EditEventActivity")
    eventually(
        "event title field", tree,
        lambda nodes: any(n.get("class") == "android.widget.EditText" and n.get("focused") == "true" for n in nodes),
    )
    adb("shell", "input", "text", FIXTURE.replace(" ", "%s"))
    wait_text(FIXTURE)
    key("KEYCODE_SOFT_LEFT")
    try:
        eventually("save closes the editor", lambda: adb("shell", "dumpsys", "activity", "activities"),
                   lambda state: any(ENTRY in l and "ResumedActivity" in l for l in state.splitlines()),
                   seconds=8)
    except AssertionError:
        try:
            nodes = tree()
        except subprocess.CalledProcessError:
            nodes = []
        for n in nodes:
            if n.get("text") or n.get("focused") == "true":
                print("editor:", n.get("resource-id", "").rsplit("/", 1)[-1], n.get("class", "").rsplit(".", 1)[-1],
                      repr(n.get("text", "")[:60]), "focused" if n.get("focused") == "true" else "")
        # Which activities were started, and what the app logged, since the editor opened.
        for line in adb("logcat", "-d", "-v", "time", "ActivityTaskManager:I", "AndroidRuntime:E",
                        "System.err:W", "*:S").splitlines()[-25:]:
            print("log:", line[:200])
        print("tasks:", [l.strip()[:120] for l in adb("shell", "dumpsys", "activity", "activities").splitlines()
                         if "* Hist" in l or "Hist #" in l][:6])
        typed = [n for n in nodes if n.get("class") == "android.widget.EditText"]
        if typed and all(n.get("text") in ("", "Type a title") for n in typed):
            # Seen on CI: the one "Add" press (adb sends DOWN and UP back to back) started the
            # editor twice; the saved one closed and an empty second one is left. Leave it.
            print("an empty second editor is open; pressing Back to leave it")
            key("KEYCODE_BACK")
        else:
            print("pressing Save again")
            key("KEYCODE_SOFT_LEFT")
    active(ENTRY)
    key("KEYCODE_5")
    active(PACKAGE + "/.DayActivity")
    wait_text(FIXTURE)
    key("KEYCODE_BACK")
    active(ENTRY)

    adb("shell", "am", "force-stop", PACKAGE)
    launch()
    eventually("same date after restart", tree, lambda nodes: current_date(nodes) == initial)
    key("KEYCODE_5")
    active(PACKAGE + "/.DayActivity")
    wait_text(FIXTURE)
    verify_no_private_data_grants()
    print("Calendar Android 11 date navigation and synthetic local event persistence passed")


def verify_three_languages():
    from datetime import date
    subprocess.run(["adb", "root"], check=True, capture_output=True, text=True, timeout=45)
    adb("wait-for-device")
    assert adb("shell", "id", "-u").strip() == "0", "AOSP emulator root required for fixture setup"
    assert "android.permission.INTERNET" not in adb("shell", "dumpsys", "package", PACKAGE)
    epoch = (date(2026, 12, 29) - date(1970, 1, 1)).days
    # This is a disposable synthetic emulator, not the owner's physical device.
    adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
    try:
        for lang, settings, language, menu, save, learning_daf, learning_amud in (
            ("en-US", "Settings", "Language", "Menu", "Save", "Temurah 9", "Sukkah 37b"),
            ("he", "הגדרות", "שפה", "תפריט", "שמור", "תמורה", "סוכה"),
            ("yi", "איינשטעלונגען", "שפראך", "מעניו", "Save", "תמורה", "סוכה"),
        ):
            for theme in (1, 2):
                set_prefs(app_language=lang, theme_choice=theme, rtl_grid=True,
                          hebrew_months=True, zm_show=False, show_daf=True, show_amud=True)
                adb("shell", "am", "start", "-W", "-n", ENTRY, "--el", "test_date", str(epoch))
                active(ENTRY)
                wait_text(menu)
                shot(f"{lang}-{theme}-month")
                key("KEYCODE_5")
                active(PACKAGE + "/.DayActivity")
                def facts(ns):
                    txt = [n.get("text", "") for n in ns]
                    return any(learning_daf in t for t in txt) and any(learning_amud in t and
                        ("37b" in t if lang == "en-US" else "ע״ב" in t) for t in txt)
                eventually("offline exact Daf and Amud", tree, facts)
                shot(f"{lang}-{theme}-learning")
                key("KEYCODE_BACK")
                active(ENTRY)
                key("KEYCODE_SOFT_LEFT")
                wait_text(settings)
                key("KEYCODE_4")
                active(PACKAGE + "/.SettingsActivity")
                wait_text(language)
                key("KEYCODE_DPAD_CENTER")
                eventually("three language self names", tree,
                    lambda ns: all(has_text(ns, v) for v in ("English", "עברית", "אידיש")))
                shot(f"{lang}-{theme}-languages")
                key("KEYCODE_BACK")
                active(PACKAGE + "/.SettingsActivity")
                key("KEYCODE_BACK")
                active(ENTRY)
                key("KEYCODE_SOFT_RIGHT")
                active(PACKAGE + "/.EditEventActivity")
                wait_text(save)
                shot(f"{lang}-{theme}-event")
                time.sleep(0.4)
                assert sum(screens(), []).count(".EditEventActivity") == 1, screens()
                key("KEYCODE_BACK")
                active(ENTRY)
                verify_no_private_data_grants()
                print("PASS language/theme", lang, theme, flush=True)
        # Verify both switches independently with the same exact date.
        for daf, amud in ((False, True), (True, False)):
            set_prefs(app_language="en-US", show_daf=daf, show_amud=amud, zm_show=False)
            adb("shell", "am", "start", "-W", "-n", ENTRY, "--el", "test_date", str(epoch))
            active(ENTRY)
            key("KEYCODE_5")
            active(PACKAGE + "/.DayActivity")
            nodes = eventually("enabled learning row", tree, lambda ns: any(
                ("Temurah 9" if daf else "Sukkah 37b") in n.get("text", "") for n in ns))
            assert not any(("Sukkah 37b" if daf else "Temurah 9") in n.get("text", "") for n in nodes)
        print("PASS: three independent languages, both themes and exact offline learning switches")
    finally:
        adb("shell", "cmd", "connectivity", "airplane-mode", "disable")


def main():
    group = sys.argv[1] if len(sys.argv) > 1 else "all"
    assert group in ("all", "events", "provider-layout", "routes-basic", "routes-mixed", "languages"), group
    install("app/build/outputs/apk/debug", PACKAGE)
    if group == "languages":
        verify_three_languages()
        return
    if group in ("all", "events"):
        verify_local_event()
    if group in ("all", "provider-layout"):
        if group == "provider-layout":
            launch()
            verify_no_private_data_grants()
        verify_zmanim_for_launcher()
        print("Calendar zmanim provider for the launcher card passed")
        verify_names_and_times_apart()
    if group in ("routes-basic", "routes-mixed"):
        # The original complete flow ends the layout check with these synthetic
        # preferences and root enabled. Restore only the same fixture conditions
        # on the fresh AOSP device; never alter a real calendar or location.
        subprocess.run(["adb", "root"], capture_output=True, text=True, timeout=45)
        adb("wait-for-device")
        if adb("shell", "id", "-u").strip() == "0":
            set_prefs(app_language="he", rtl_grid=False, zm_24h=True)
        verify_one_copy(group)
    elif group == "all":
        verify_one_copy()


if __name__ == "__main__":
    main()
