#!/usr/bin/env python3
"""Fail if any of the three language resources or format arguments is missing."""
import re
import xml.etree.ElementTree as ET
from pathlib import Path

root = Path(__file__).resolve().parents[1]
res = root / "app/src/main/res"
def load(folder):
    entries = ET.parse(res / folder / "strings.xml").getroot()
    values = {x.attrib["name"]: x.text or "" for x in entries}
    assert len(values) == len(entries), folder
    assert all(values.values()), folder
    return values
base = load("values")
for folder in ("values-b+he", "values-b+yi"):
    vals = load(folder)
    assert vals.keys() == base.keys(), (folder, vals.keys() ^ base.keys())
    for key in base:
        fmt = lambda s: sorted(re.findall(r"%\d+\$[ds]", s))
        assert fmt(vals[key]) == fmt(base[key]), (folder, key)
assert load("values-b+yi")["sk_save"] == "Save"
source = "\n".join(p.read_text() for p in (root/"app/src/main/java").rglob("*.kt"))
assert not re.search(r"\bUi\.tr\(|\bhebrewText\b|\bzmNames\b", source)
used = set(re.findall(r"R\.string\.(\w+)", source))
assert used <= base.keys(), sorted(used - base.keys())
print(f"PASS: {len(base)} matching keys, 3 independent locales, complete format arguments, Yiddish Save")
