#!/usr/bin/env python3
"""Generate the offline daily-learning table from Hebcal's public JSON API.

Dataset (CC BY 4.0): https://www.hebcal.com/home/195/jewish-calendar-rest-api
Daf Yomi (F=on) and Dirshu Amud HaYomi (ayd=on) are independent schedules.
No download happens on the handset. This manually invoked maintainer script
checks every returned day and round-trips the compact span representation.
"""
import argparse
import datetime as dt
import hashlib
import json
import pathlib
import re
import time
import urllib.parse
import urllib.request

FIRST = dt.date(2016, 1, 1)
LAST = dt.date(2040, 12, 31)
AMUD_START = dt.date(2023, 10, 16)
EPOCH = dt.date(1970, 1, 1)
ENDPOINT = "https://www.hebcal.com/hebcal"
CATEGORIES = {"dafyomi": "D", "dirshuAmudYomi": "A"}
GEMATRIA = dict(zip("אבגדהוזחטיכלמנסעפצקרשת", [1,2,3,4,5,6,7,8,9,10,20,30,40,50,60,70,80,90,100,200,300,400]))
GEMATRIA.update({"ך": 20, "ם": 40, "ן": 50, "ף": 80, "ץ": 90})
TITLE = re.compile(r"([A-Za-z .'-]+) ([1-9][0-9]{0,2})([ab]?)\Z")
HE_DAF = re.compile(r"([א-ת ׳״'\-]+) דף ([א-ת׳״]+)\Z")
HE_AMUD = re.compile(r"([א-ת ׳״'\-]+) ([א-ת׳״]+) ([אב])\Z")


def days(first, last):
    while first <= last:
        yield first
        first += dt.timedelta(days=1)


def validate_item(item, first, last):
    category = item["category"]
    if category not in CATEGORIES:
        raise ValueError(f"Unexpected category: {category}")
    series = CATEGORIES[category]
    date = dt.date.fromisoformat(item["date"])
    if not first <= date <= last:
        raise ValueError(f"Unexpected date: {date}")
    title = TITLE.fullmatch(item["title"])
    he = (HE_DAF if series == "D" else HE_AMUD).fullmatch(item["hebrew"])
    if title is None or he is None:
        raise ValueError(f"Unexpected assignment format: {item}")
    tractate, page_text, side = title.groups()
    page = int(page_text)
    if page < 2 or (series == "D" and side) or (series == "A" and side not in ("a", "b")):
        raise ValueError(f"Invalid page or side: {item}")
    hebrew, he_page = he.groups()[:2]
    if not tractate.strip() == tractate or not hebrew.strip() == hebrew:
        raise ValueError(f"Unexpected whitespace in tractate: {item}")
    if sum(GEMATRIA.get(ch, 0) for ch in he_page) != page:
        raise ValueError(f"Mismatched Hebrew page: {item}")
    if series == "A" and he.group(3) != {"a": "א", "b": "ב"}[side]:
        raise ValueError(f"Mismatched Hebrew side: {item}")
    return series, date, (tractate, hebrew, page, side)


def validate_response(payload, first, last):
    if payload["range"] != {"start": first.isoformat(), "end": last.isoformat()}:
        raise ValueError("Hebcal returned a different date range")
    values = {"D": {}, "A": {}}
    for item in payload["items"]:
        series, date, value = validate_item(item, first, last)
        if date in values[series]:
            raise ValueError(f"Duplicate {series} assignment: {date}")
        values[series][date] = value
    for series in values:
        expected = set(days(max(first, AMUD_START) if series == "A" else first, last))
        if values[series].keys() != expected:
            raise ValueError(f"{series} date coverage mismatch: missing={expected - values[series].keys()}, unexpected={values[series].keys() - expected}")
    return values


def score(value):
    name, hebrew, page, side = value
    return page if not side else page * 2 + (side == "b")


def encode(values):
    # One span per consecutive pages/half-pages, no speculative schedule model.
    lines = ["HEBCAL_LEARNING_1\t" + FIRST.isoformat() + "\t" + AMUD_START.isoformat() + "\t" + LAST.isoformat()]
    for series in ("D", "A"):
        start = prev = None
        base = preceding = None
        for date, reading in sorted(values[series].items()):
            if (prev is not None and date == prev + dt.timedelta(days=1)
                    and reading[:2] == preceding[:2] and score(reading) == score(preceding) + 1):
                prev, preceding = date, reading
                continue
            if start is not None:
                lines.append(span_line(series, start, prev, base))
            start = prev = date
            base = preceding = reading
        if start is not None:
            lines.append(span_line(series, start, prev, base))
    return "\n".join(lines) + "\n"


def span_line(series, first, last, value):
    name, hebrew, page, side = value
    return "\t".join(map(str, (series, (first - EPOCH).days, (last - first).days + 1,
                              name, hebrew, page, side or "-")))


def decode(data):
    rows = {"D": {}, "A": {}}
    for line in data.splitlines()[1:]:
        series, epoch, count, name, hebrew, page, side = line.split("\t")
        first = EPOCH + dt.timedelta(days=int(epoch))
        page, count = int(page), int(count)
        for offset in range(count):
            if series == "D":
                p, s = page + offset, ""
            else:
                value = page * 2 + (side == "b") + offset
                p, s = value // 2, ("a", "b")[value % 2]
            d = first + dt.timedelta(days=offset)
            if d in rows[series]:
                raise ValueError("Overlapping span")
            rows[series][d] = name, hebrew, p, s
    return rows


def fetch(year, first, last, cache):
    cache_file = cache / f"{year}.json" if cache is not None else None
    if cache_file is not None and cache_file.exists():
        return json.loads(cache_file.read_bytes())
    url = ENDPOINT + "?" + urllib.parse.urlencode({"v": 1, "cfg": "json", "F": "on", "ayd": "on",
                                                    "start": first.isoformat(), "end": last.isoformat()})
    for attempt in range(4):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "ShomerCalendar-offline-data-maintainer/1.0"})
            with urllib.request.urlopen(req, timeout=60) as response:
                raw = response.read(2_000_001)
            if len(raw) > 2_000_000:
                raise ValueError("Oversized Hebcal response")
            payload = json.loads(raw)
            validate_response(payload, first, last)
            if cache_file is not None:
                cache_file.write_bytes(raw)
            # Keep maintainers' batch requests polite and sequential.
            time.sleep(0.5)
            return payload
        except (OSError, TimeoutError) as exc:
            if attempt == 3:
                raise
            print(f"{year}: {exc}; retrying", flush=True)
            time.sleep(2 ** (attempt + 1))
    raise AssertionError("unreachable")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=pathlib.Path,
                        default=pathlib.Path("app/src/main/assets/hebcal-learning.tsv"))
    parser.add_argument("--cache-dir", type=pathlib.Path, help="Optional directory of original annual API responses")
    args = parser.parse_args()
    if args.cache_dir is not None:
        args.cache_dir.mkdir(parents=True, exist_ok=True)
    values = {"D": {}, "A": {}}
    versions = set()
    names = {}
    for year in range(FIRST.year, LAST.year + 1):
        first, last = max(FIRST, dt.date(year, 1, 1)), min(LAST, dt.date(year, 12, 31))
        payload = fetch(year, first, last, args.cache_dir)
        versions.add(payload.get("version", "(unspecified)"))
        result = validate_response(payload, first, last)
        for series in values:
            if values[series].keys() & result[series].keys():
                raise ValueError("Overlapping date ranges")
            values[series].update(result[series])
            for reading in result[series].values():
                name, hebrew = reading[:2]
                if names.setdefault(name, hebrew) != hebrew:
                    raise ValueError(f"Inconsistent Hebrew name for {name}: {hebrew}")
        print(f"{year}: Daf {len(result['D'])}, Amud {len(result['A'])}", flush=True)
    for series in values:
        start = FIRST if series == "D" else AMUD_START
        if values[series].keys() != set(days(start, LAST)):
            raise ValueError("Invalid final coverage")
    data = encode(values)
    if decode(data) != values:
        raise ValueError("Compressed table round-trip failed")
    args.output.parent.mkdir(parents=True, exist_ok=True)
    tmp = args.output.with_suffix(".tmp")
    tmp.write_text(data, encoding="utf-8", newline="\n")
    tmp.replace(args.output)
    print(f"Hebcal API versions: {sorted(versions)}")
    print(f"Daf {len(values['D'])}; Amud {len(values['A'])}; {len(data.splitlines()) - 1} spans; SHA256={hashlib.sha256(data.encode()).hexdigest()}")
    print("Tractates:", names)


if __name__ == "__main__":
    main()
