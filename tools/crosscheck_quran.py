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
    ("King Fahd Complex Hafs data v18 (copy of qurancomplex.gov.sa files on GitHub)",
     "https://raw.githubusercontent.com/thetruetruth/quran-data-kfgqpc/main/hafs/data/hafsData_v18.json", "kfgqpc"),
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


# Word by word comparison with the King Fahd Complex (QPC) encoding. The two texts write some
# marks with different code points; these are mapped to one form first. Differences that remain
# are grouped by which marks or letters differ, for a person to review.
PAUSE = set("\u06D6\u06D7\u06D8\u06D9\u06DA\u06DB\u06DD\u06DE\u06E9")
MAP_TANZIL = {"\u0649": "\u064A", "\u06DF": "0", "\u0652": "o", "\u06EC": "\u06EB"}
MAP_QPC = {"\u0649": "\u064A", "\u0652": "0", "\u06E1": "o", "\u0657": "\u064B", "\u065E": "\u064C",
           "\u0656": "\u064D", "\u06EC": "\u06EB"}
IQLAB = {"\u064B": "\u064E", "\u064C": "\u064F", "\u064D": "\u0650"}
KNOWN = {
    ("ARABIC FATHA", "ARABIC MADDAH ABOVE"): "Same reading, different encoding: Tanzil writes hamza, fatha and alef "
                                            "(e.g. ٱلْـَٔاخِرَةِ), the King Fahd text alef with hamza and madda (ٱلۡأٓخِرَةِ).",
    ("", "ARABIC SMALL HIGH MADDA"): "The King Fahd text draws the sajdah line over the word; Tanzil puts ۩ after it.",
    ("ARABIC HAMZA ABOVE", "ARABIC HAMZA BELOW"): "Hamza with kasra on a yeh seat: Tanzil draws it above the seat "
                                                  "(تِلْقَآئِ), the printed Mushaf below (تِلۡقَآيِٕ). Same reading.",
}


def mushaf_words(t, mp):
    out = []
    for w in unicodedata.normalize("NFD", t).split():
        w = "".join(mp.get(ch, ch) for ch in w
                    if ch not in PAUSE and ch != "\u0640" and unicodedata.category(ch) != "Nd")
        if not w:
            continue
        if "\u06E2" in w or "\u06ED" in w:  # tanween before an iqlab meem is written as one haraka
            w = "".join(IQLAB.get(ch, ch) for ch in w)
        letters_ = tuple(ch for ch in w if unicodedata.category(ch) not in ("Mn", "Lm"))
        marks = tuple(sorted(ch for ch in w if unicodedata.category(ch) in ("Mn", "Lm")))
        if not letters_ and out:  # a sign written after a space (like the sakt ۜ) belongs to the word before
            out[-1] = (out[-1][0], tuple(sorted(out[-1][1] + marks)))
            continue
        out.append((letters_, marks))
    return out


def word_report(ayahs, other, basmala):
    groups = collections.defaultdict(list)
    for s, a, t in ayahs:
        o = other.get(f"{s}:{a}")
        if o is None:
            continue
        body, _ = drop_basmala(s, a, t, basmala)
        x, y = mushaf_words(body, MAP_TANZIL), mushaf_words(o, MAP_QPC)
        if len(x) != len(y):
            groups[("word count", f"{len(x)} words in Tanzil", f"{len(y)} in this copy")].append(f"{s}:{a}")
            continue
        for wx, wy in zip(x, y):
            if wx != wy:
                cx, cy = collections.Counter(wx[1]), collections.Counter(wy[1])
                if wx[0] != wy[0]:
                    cx, cy = collections.Counter(wx[0] + wx[1]), collections.Counter(wy[0] + wy[1])
                key = ("letters" if wx[0] != wy[0] else "marks",
                       "+".join(unicodedata.name(c, c) for c in sorted((cx - cy).elements())),
                       "+".join(unicodedata.name(c, c) for c in sorted((cy - cx).elements())))
                groups[key].append(f"{s}:{a}")
    total = sum(len(v) for v in groups.values())
    out = ["### Word by word, after mapping encoding differences", "",
           f"Words that still differ: {total}, in {len(groups)} groups.", ""]
    for key, where in sorted(groups.items(), key=lambda kv: -len(kv[1])):
        kind, mine, theirs = key
        note = KNOWN.get((mine, theirs), "Review by hand.")
        if kind == "word count":
            note = "Tanzil splits a word that the Mushaf writes joined (for example لَّوْ مَا / لَّوۡمَا). Same letters."
        elif (mine, theirs) == ("ARABIC HAMZA ABOVE", "ARABIC LETTER HAMZA"):
            note = "Same word, the hamza written as a mark in Tanzil and as a small letter here (فَٱدَّٰرَْٰٔتُمْ)."
        out.append(f"- {len(where)} × {kind}: Tanzil has `{mine or '-'}`, this copy has `{theirs or '-'}`. {note}")
        out.append(f"  - {', '.join(where[:20])}{' …' if len(where) > 20 else ''}")
    out.append("")
    return out


def page_report(ayahs, kpages):
    import bisect
    import xml.etree.ElementTree as ET
    root = ET.parse(os.path.join(ROOT, "app", "src", "main", "assets", "quran", "quran-data.xml")).getroot()
    start = {int(x.get("index")): int(x.get("start")) for x in root.iter("sura")}
    idx = lambda s, a: start[s] + a - 1  # noqa: E731
    pages = [idx(int(p.get("sura")), int(p.get("aya"))) for p in root.iter("page")]
    juzs = [idx(int(p.get("sura")), int(p.get("aya"))) for p in root.iter("juz")]
    pd, jd = [], []
    for s, a, _ in ayahs:
        k = kpages.get(f"{s}:{a}")
        if not k:
            continue
        i = idx(s, a)
        p, j = bisect.bisect_right(pages, i), bisect.bisect_right(juzs, i)
        if p != k[0]:
            pd.append(f"{s}:{a} (Tanzil page {p}, this copy {k[0]})")
        if j != k[1]:
            jd.append(f"{s}:{a} (Tanzil juz {j}, this copy {k[1]})")
    return ["### Page and juz of each ayah", "",
            f"- Ayahs on a different page: {len(pd)}", *[f"  - {x}" for x in pd[:80]],
            f"- Ayahs in a different juz: {len(jd)}", *[f"  - {x}" for x in jd], ""]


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
            if field == "kfgqpc":
                other = {f"{v['sora']}:{v['aya_no']}": v["aya_text"] for v in data}
                kpages = {f"{v['sora']}:{v['aya_no']}": (v["page"], v["jozz"]) for v in data}
            else:
                other = {v["verse_key"]: v[field] for v in data["verses"] if v.get(field)}
                kpages = None
        except Exception as e:  # noqa: BLE001
            out += [f"Not available: {e}", ""]
            continue
        reached += 1
        res, only_mine, only_theirs = compare(ayahs, other, basmala)
        qpc = "qpc" in field or field == "kfgqpc"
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
        if qpc:
            out += word_report(ayahs, other, basmala)
        if kpages:
            out += page_report(ayahs, kpages)
    if not reached:
        out.append("No other copy could be reached. Run this again before a release.")
    with open(REPORT_PATH, "w", encoding="utf-8") as f:
        f.write("\n".join(out) + "\n")
    print("\n".join(out)[:6000])


if __name__ == "__main__":
    main()
