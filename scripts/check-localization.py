#!/usr/bin/env python3
"""Fail if any of the three language resources or format arguments is missing."""
import re
import xml.etree.ElementTree as ET
from pathlib import Path

root = Path(__file__).resolve().parents[1]
res = root / "app/src/main/res/values"
def load(filename, prefix=""):
    entries = ET.parse(res / filename).getroot()
    assert all(x.attrib["name"].startswith(prefix) for x in entries)
    values = {x.attrib["name"].removeprefix(prefix): x.text or "" for x in entries}
    assert len(values) == len(entries), filename
    assert all(values.values()), filename
    return values
base = load("strings.xml")
for code in ("he", "yi"):
    vals = load(f"strings_{code}.xml", code+"_")
    assert vals.keys() == base.keys(), (code, vals.keys() ^ base.keys())
    for key in base:
        fmt = lambda s: sorted(re.findall(r"%\d+\$[ds]", s))
        assert fmt(vals[key]) == fmt(base[key]), (code, key)
assert load("strings_yi.xml", "yi_")["sk_save"] == "Save"
source = "\n".join(p.read_text() for p in (root/"app/src/main/java").rglob("*.kt"))
assert not re.search(r"\bUi\.tr\(|\bhebrewText\b|\bzmNames\b", source)
used = set(re.findall(r"R\.string\.(\w+)", source))
assert used <= base.keys() | {"he_"+k for k in base} | {"yi_"+k for k in base}, sorted(used - base.keys())
for key in base:
    assert f"R.string.{key} -> if (hebrew) R.string.he_{key} else R.string.yi_{key}" in source, key
print(f"PASS: {len(base)} matching keys, 3 explicit locale tables; complete format arguments, Yiddish Save")
