# Offline Daf Yomi and Dirshu Amud Yomi schedule

Calendar contains only date/tractate/page/side metadata obtained from the
[Hebcal public JSON API](https://www.hebcal.com/home/195/jewish-calendar-rest-api).
Hebcal's API data is licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)
(credit: Hebcal.com; compacted into an indexed span table). It does not contain
the text of the study material. On-device Internet access is not needed.

The two schedules are independent:
- `F=on` / `dafyomi`: full Daf Yomi page on each date, 2016-01-01 through 2040-12-31.
- `ayd=on` / `dirshuAmudYomi`: Dirshu Amud HaYomi, with exact page **and** side,
  2023-10-16 (the start of the program) through 2040-12-31.

These dates cover the current device's ten-year navigation window. The lookup
returns no Amud assignment before the program starts or after the bundled
coverage; the caller can retain its pre-existing offline KosherJava Daf Yomi
calculation outside the bundled Daf Yomi range. Neither schedule is inferred
from the other. Dates are the selected Gregorian `LocalDate` corresponding to
the day on the user's calendar, not the download device's clock or time zone.

Maintainers can reproduce the data from the repository root:

```sh
python3 scripts/generate-hebcal-learning.py
```

To retain the annual source JSON for comparison and avoid requesting unchanged
annual ranges again:

```sh
python3 scripts/generate-hebcal-learning.py --cache-dir /tmp/hebcal-learning-json
```

The generator verifies range, exact series categories, complete per-day
coverage, no duplicates, tractate format, positive page and valid side,
agreement between Hebrew and English page and side, consistent Hebrew
tractate names, and exact expansion of every compressed span back to the
original metadata. It performs sequential annual requests with bounded
response sizes, a timeout, brief pauses, and limited retries. Output is stable
for the same assignments: changing response timestamps and API version strings
do not affect the output. The asset must be committed only after validation.

The runtime parser rejects unknown versions, overlarge/malformed files,
incorrect side, non-contiguous dates and out-of-range spans. The table is
immutable, loaded once per process, and uses binary search by epoch day.

Hebcal endpoint configuration:
https://github.com/hebcal/hebcal-api-go/blob/main/internal/webconfig/dailyLearningConfig.json
