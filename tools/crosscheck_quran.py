#!/usr/bin/env python3
"""Compares the bundled Tanzil Quran text, ayah by ayah, with other published copies.

Reads app/src/main/assets/quran/quran-uthmani.txt (never changes it) and writes
tools/crosscheck-report.md. The report is for a person to review. Three comparisons per source:

1. Full text: every letter, harakah, pause mark and space, after both sides get the same Unicode
   canonical ordering (NFD), which only reorders stacked marks and splits letters like U+0623
   into alef + hamza above. Nothing else is changed.
2. Letters and harakat: like 1, but pause marks, ayah-end signs, tatweel and spaces are left out
   and a few marks that the two encodings write with different code points are mapped to one
   (listed in EQUIV below).
3. Letters only: every mark is left out.

Tanzil writes the basmala at the start of ayah 1 of 112 surahs; other copies keep it separate.
Those four words are removed before comparing, only if their letters are the letters of 1:1.
"""
import collections
import datetime
import json
import os
import sys
import time
import unicodedata
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEXT_PATH = os.path.join(ROOT, "app", "src", "main", "assets", "quran", "quran-uthmani.txt")
REPORT_PATH = os.path.join(ROOT, "tools", "crosscheck-report.md")

SOURCES = [
    ("quran.com API v4, text_uthmani", "https://api.quran.com/api/v4/quran/verses/uthmani", "text_uthmani"),
    ("quran.com API v4, text_qpc_hafs (King Fahd Complex QPC Hafs text)",
     "https://api.quran.com/api/v4/quran/verses/qpc_hafs", "text_qpc_hafs"),
]
UA = {"User-Agent": "OneReaderQuran-crosscheck/1.0 (+GitHub Actions)"}

# Same mark, different code point in the two encodings (used only by comparison 2).
EQUIV = {
    "ۡ": "ْ",  # small high dotless head of khah (QPC sukun) -> sukun
    "ࣰ": "ً",  # open fathatan -> fathatan
    "ࣱ": "ٌ",  # open dammatan -> dammatan
    "ࣲ": "ٍ",  # open kasratan -> kasratan
}
# Left out by comparison 2: pause marks, ayah-end and rub signs, sajdah sign, tatweel.
NOT_LETTERS_OR_HARAKAT = set("ۖۗۘۙۚۛۜ۝۞۩ـ")


def get(url, tries=4):
    for i in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as r:
                return r.read()
        except Exception as e:  # noqa: BLE001
            if i == tries - 1:
                raise
            print(f"retry {url}: {e}")
            time.sleep(3 * (i + 1))


def load_tanzil():
    ayahs = []
    with open(TEXT_PATH, encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n").lstrip("﻿")
            if not line or line.startswith("#"):
                continue
            s, a, t = line.split("|", 2)
            ayahs.append((int(s), int(a), t))
    if len(ayahs) != 6236:
        sys.exit(f"expected 6236 ayahs, found {len(ayahs)}")
    return ayahs


def drop_basmala(s, a, t, basmala):
    """Removes the 4-word basmala that Tanzil puts before ayah 1, if its letters are those of 1:1.

    Surahs 95 and 97 start with a shadda on the first letter (joining with the previous surah),
    so the words are matched by letters, not byte for byte."""
    if a == 1 and s not in (1, 9):
        words = t.split(" ")
        if len(words) > 4 and letters(" ".join(words[:4])) == letters(basmala):
            return " ".join(words[4:]), True
    return t, False


def full(t):
    return " ".join(unicodedata.normalize("NFD", t).split())


def harakat(t):
    out = []
    for ch in unicodedata.normalize("NFD", t):
        ch = EQUIV.get(ch, ch)
        if ch in NOT_LETTERS_OR_HARAKAT or ch.isspace() or unicodedata.category(ch) in ("Nd", "Cf"):
            continue
        out.append(ch)
    return "".join(out)


def letters(t):
    out = []
    for ch in unicodedata.normalize("NFD", t):
        if unicodedata.category(ch) in ("Mn", "Me", "Lm", "Cf", "Nd") or ch.isspace():
            continue
        if ch in NOT_LETTERS_OR_HARAKAT or ch in "ۥۦ":
            continue
        out.append("ا" if ch == "ٱ" else ch)  # alef wasla -> alef
    return "".join(out)


def show(t):
    return " ".join(f"{ord(c):04X}" for c in t)


def first_diff(x, y):
    i = 0
    while i < min(len(x), len(y)) and x[i] == y[i]:
        i += 1
    return i


def compare(ayahs, other, basmala):
    res = {"full": [], "harakat": [], "letters": [], "missing": [], "basmala": 0}
    only_mine, only_theirs = collections.Counter(), collections.Counter()
    for s, a, t in ayahs:
        o = other.get(f"{s}:{a}")
        if o is None:
            res["missing"].append(f"{s}:{a}")
            continue
        body, cut = drop_basmala(s, a, t, basmala)
        res["basmala"] += cut
        for name, fn in (("full", full), ("harakat", harakat), ("letters", letters)):
            x, y = fn(body), fn(o)
            if x != y:
                i = first_diff(x, y)
                res[name].append((s, a, x[max(0, i - 6):i + 6], y[max(0, i - 6):i + 6]))
        mine_chars = collections.Counter(harakat(body))
        their_chars = collections.Counter(harakat(o))
        only_mine.update(mine_chars - their_chars)
        only_theirs.update(their_chars - mine_chars)
    return res, only_mine, only_theirs


def main():
    ayahs = load_tanzil()
    basmala = ayahs[0][2]
    now = datetime.datetime.now(datetime.timezone.utc).isoformat(timespec="seconds")
    out = ["# Quran text cross-check", "", f"Run: {now}", "",
           "The bundled Tanzil Uthmani text compared, ayah by ayah, with other published copies.",
           "See tools/crosscheck_quran.py for exactly what each comparison ignores.", ""]
    reached = 0
    for label, url, field in SOURCES:
        out += [f"## {label}", ""]
        try:
            data = json.loads(get(url))
            other = {v["verse_key"]: v[field] for v in data["verses"] if v.get(field)}
        except Exception as e:  # noqa: BLE001
            out += [f"Not available: {e}", ""]
            continue
        reached += 1
        res, only_mine, only_theirs = compare(ayahs, other, basmala)
        out += [
            f"- Ayahs in this copy: {len(other)} (Tanzil: {len(ayahs)}). Missing here: {len(res['missing'])}",
            f"- Basmala prefix removed from Tanzil ayah 1 of {res['basmala']} surahs",
            f"- 1. Full text differs (letters, harakat, pause marks, spaces): {len(res['full'])} ayahs",
            f"- 2. Letters and harakat differ: {len(res['harakat'])} ayahs",
            f"- 3. Letters differ: {len(res['letters'])} ayahs",
            "",
        ]
        if only_mine or only_theirs:
            out += ["Code points counted in comparison 2 that one side has more of:", "",
                    "| Code point | Name | Extra in Tanzil | Extra in this copy |", "|---|---|---|---|"]
            for ch in sorted(set(only_mine) | set(only_theirs)):
                out.append(f"| U+{ord(ch):04X} | {unicodedata.name(ch, '?')} | {only_mine[ch]} | {only_theirs[ch]} |")
            out.append("")
        for name, title in (("letters", "Letter differences"), ("harakat", "Letter or harakah differences"),
                            ("full", "Full text differences")):
            rows = res[name]
            if not rows:
                continue
            out += [f"### {title} (first 60 of {len(rows)})", ""]
            for s, a, x, y in rows[:60]:
                out += [f"- {s}:{a}", f"  - Tanzil: `{x}` ({show(x)})", f"  - Other:  `{y}` ({show(y)})"]
            out.append("")
        if res["missing"]:
            out += ["Missing ayahs: " + ", ".join(res["missing"][:50]), ""]
    if not reached:
        out.append("No other copy could be reached. Run this again before a release.")
    with open(REPORT_PATH, "w", encoding="utf-8") as f:
        f.write("\n".join(out) + "\n")
    print("\n".join(out)[:6000])


if __name__ == "__main__":
    main()
