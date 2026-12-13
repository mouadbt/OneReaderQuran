#!/usr/bin/env python3
"""Integrity checks for the bundled Quran text. Runs on every CI build; any failure stops the build.

Checks:
  1. Each data file matches the SHA-256 recorded in tools/quran.lock.json when it was downloaded.
  2. The app's compiled-in hashes (QuranIntegrity.kt) match the lock file.
  3. hafs.tsv (the text the app shows) is exactly what tools/quran_assets.py builds from the King Fahd
     Complex file: every ayah's text is the file's text, byte for byte.
  4. Both texts: 114 surahs, 6236 ayahs, numbered in order, with the standard per-surah ayah counts
     (Hafs, Kufan count). Each King Fahd ayah ends with its own number.
  5. 30 juz with the standard start ayahs, 240 hizb quarters, 604 pages, the 15 sajdahs.
"""
import hashlib
import json
import os
import re
import sys
import unicodedata
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "tools"))
import quran_assets  # noqa: E402

LOCK = os.path.join(ROOT, "tools", "quran.lock.json")
HAFS = os.path.join(ROOT, "app/src/main/assets/quran/hafs.tsv")
KFGQPC = os.path.join(ROOT, "tools/kfgqpc/hafsData_v18.json")
TEXT = os.path.join(ROOT, "app/src/main/assets/quran/quran-uthmani.txt")
META = os.path.join(ROOT, "app/src/main/assets/quran/quran-data.xml")
KOTLIN = os.path.join(ROOT, "app/src/main/java/io/github/mouadbt/onereaderquran/data/QuranIntegrity.kt")

# Standard ayah counts per surah (Hafs 'an 'Asim, Kufan count). Total 6236.
COUNTS = [7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135, 112, 78, 118, 64,
          77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85, 54, 53, 89, 59, 37, 35, 38, 29, 18, 45, 60,
          49, 62, 55, 78, 96, 29, 22, 24, 13, 14, 11, 11, 18, 12, 12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46,
          42, 29, 19, 36, 25, 22, 17, 19, 26, 30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11, 11, 8, 3, 9, 5, 4, 7, 3, 6, 3,
          5, 4, 5, 6]
# Standard start of each juz in the Madinah Mushaf (where its ۞ juz mark is printed).
JUZ = [(1, 1), (2, 142), (2, 253), (3, 93), (4, 24), (4, 148), (5, 82), (6, 111), (7, 88), (8, 41), (9, 93), (11, 6),
       (12, 53), (15, 1), (17, 1), (18, 75), (21, 1), (23, 1), (25, 21), (27, 56), (29, 46), (33, 31), (36, 28),
       (39, 32), (41, 47), (46, 1), (51, 31), (58, 1), (67, 1), (78, 1)]
SAJDA = [(7, 206), (13, 15), (16, 50), (17, 109), (19, 58), (22, 18), (22, 77), (25, 60), (27, 26), (32, 15), (38, 24),
         (41, 38), (53, 62), (84, 21), (96, 19)]

errors = []
warnings = []


def err(msg):
    errors.append(msg)


def sha(path):
    with open(path, "rb") as f:
        return hashlib.sha256(f.read()).hexdigest()


def main():
    assert len(COUNTS) == 114 and sum(COUNTS) == 6236
    if not os.path.exists(LOCK):
        print("::error::tools/quran.lock.json is missing. Run the 'Fetch Quran data' workflow first.")
        sys.exit(1)
    lock = json.load(open(LOCK, encoding="utf-8"))
    for rel, info in lock["files"].items():
        p = os.path.join(ROOT, rel)
        if not os.path.exists(p):
            err(f"missing data file {rel}")
        elif sha(p) != info["sha256"]:
            err(f"{rel} changed since it was downloaded (SHA-256 mismatch)")

    kt = open(KOTLIN, encoding="utf-8").read()
    for const, rel in (("HAFS_SHA256", "app/src/main/assets/quran/hafs.tsv"),
                       ("TEXT_SHA256", "app/src/main/assets/quran/quran-uthmani.txt"),
                       ("META_SHA256", "app/src/main/assets/quran/quran-data.xml")):
        m = re.search(const + r'\s*=\s*"([0-9a-f]*)"', kt)
        if rel not in lock["files"]:
            err(f"{rel} is not in tools/quran.lock.json")
        elif not m or m.group(1) != lock["files"][rel]["sha256"]:
            err(f"QuranIntegrity.{const} does not match tools/quran.lock.json")

    # The shown text is the King Fahd file's text, byte for byte
    with open(KFGQPC, "rb") as f:
        source = f.read()
    with open(META, "rb") as f:
        meta_bytes = f.read()
    with open(HAFS, "rb") as f:
        hafs_bytes = f.read()
    try:
        if quran_assets.build(source, meta_bytes) != hafs_bytes:
            err("hafs.tsv is not what tools/quran_assets.py builds from the King Fahd file")
    except quran_assets.DataError as e:
        err(f"King Fahd file: {e}")
    rows = [line.split("\t") for line in hafs_bytes.decode("utf-8").split("\n") if line and not line.startswith("#")]
    expect = [(s + 1, a + 1) for s in range(114) for a in range(COUNTS[s])]
    if any(len(r) != 6 for r in rows) or [(int(r[0]), int(r[1])) for r in rows] != expect:
        err("hafs.tsv: ayah numbering differs from the standard")
    else:
        for r in rows:
            if not r[4].endswith("\u00a0" + quran_assets.arabic_number(int(r[1]))):
                err(f"hafs.tsv: {r[0]}:{r[1]} does not end with its own number")
        pages, quarters = [], []
        for r in rows:
            pos, page, quarter = (int(r[0]), int(r[1])), int(r[2]), int(r[3])
            if page == len(pages) + 1:
                pages.append(pos)
            elif page != len(pages):
                err(f"hafs.tsv: page out of order at {pos}")
            if quarter == len(quarters) + 1:
                quarters.append(pos)
            elif quarter != len(quarters):
                err(f"hafs.tsv: hizb quarter out of order at {pos}")
        if len(pages) != 604 or pages[:2] != [(1, 1), (2, 1)]:
            err(f"hafs.tsv: {len(pages)} pages (expected 604, page 1 = 1:1, page 2 = 2:1)")
        if len(quarters) != 240:
            err(f"hafs.tsv: {len(quarters)} hizb quarters, expected 240")
        elif quarters[::8] != JUZ:
            err(f"hafs.tsv: juz starts (every 8th hizb quarter) differ from the standard: {quarters[::8]}")
        sajdas = [(int(r[0]), int(r[1])) for r in rows if "\u06e9" in r[4]]
        if sajdas != SAJDA:
            err(f"hafs.tsv: sajdah signs differ from the standard list: {sajdas}")

    # Text structure
    ayahs = []
    with open(TEXT, encoding="utf-8") as f:
        for line in f:
            line = line.rstrip("\n").rstrip("\r").lstrip("﻿")
            if not line or line.startswith("#"):
                continue
            s, a, t = line.split("|", 2)
            ayahs.append((int(s), int(a), t))
    if len(ayahs) != 6236:
        err(f"{len(ayahs)} ayahs, expected 6236")
    expect = [(s + 1, a + 1) for s in range(114) for a in range(COUNTS[s])]
    got = [(s, a) for s, a, _ in ayahs]
    if got != expect:
        first = next((k for k, (x, y) in enumerate(zip(got, expect)) if x != y), min(len(got), len(expect)))
        err(f"ayah numbering differs from the standard at position {first}")
    empty = [f"{s}:{a}" for s, a, t in ayahs if not t.strip()]
    if empty:
        err(f"empty ayahs: {empty[:10]}")

    # Metadata
    root = ET.parse(META).getroot()
    suras = root.iter("sura")
    suras = [e for e in root.iter("sura")]
    if len(suras) != 114:
        err(f"metadata has {len(suras)} surahs")
    start = 0
    for k, e in enumerate(suras):
        if int(e.get("index")) != k + 1 or int(e.get("ayas")) != COUNTS[k] or int(e.get("start")) != start:
            err(f"metadata for surah {k + 1} disagrees (index/ayas/start)")
        start += COUNTS[k]

    # Copy and share: the app leaves out the basmala that Tanzil writes at the start of ayah 1 (surahs
    # other than 1 and 9) when the first four words' letters are the basmala's. All 112 must match.
    def letters(x):
        return "".join(c for c in x if c != " " and c != "\u0640" and unicodedata.category(c) != "Mn")
    basmala = letters(ayahs[0][2]) if ayahs else ""
    split = [s for s, a, t in ayahs if a == 1 and s not in (1, 9) and letters(" ".join(t.split(" ")[:4])) == basmala]
    if len(split) != 112:
        err(f"basmala prefix found in {len(split)} of 112 surahs")

    for w in warnings:
        print(f"::warning::{w}")
    for e in errors:
        print(f"::error::Quran data check failed: {e}")
    if errors:
        sys.exit(1)
    print("Quran data OK: King Fahd text rebuilt byte for byte, 114 surahs, 6236 ayahs, hashes match, "
          "30 juz, 240 hizb quarters, 604 pages, 15 sajdahs.")


if __name__ == "__main__":
    main()
