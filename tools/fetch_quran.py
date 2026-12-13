#!/usr/bin/env python3
"""Download the Quran text, its metadata and the Quran font from their official sources.

Runs in GitHub Actions (see .github/workflows/fetch-quran-data.yml). Files are saved
byte for byte as served. Nothing here edits the Quran text. The SHA-256 of every file
goes into tools/quran.lock.json, and verify_quran.py checks it on every build.

Sources:
  - Quran text: Tanzil Project, Uthmani script (Hafs), https://tanzil.net  (CC BY 3.0, verbatim only)
  - Metadata (surah list, juz, hizb quarters, pages, sajdahs): Tanzil Project
  - Font: Amiri Quran, https://github.com/aliftype/amiri  (SIL Open Font License 1.1)
A second, independent copy (quran.com API) is used only to cross-check the text letter by letter.
"""
import datetime
import hashlib
import io
import json
import os
import sys
import time
import unicodedata
import urllib.request
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
TEXT_PATH = os.path.join(ASSETS, "quran", "quran-uthmani.txt")
META_PATH = os.path.join(ASSETS, "quran", "quran-data.xml")
FONT_PATH = os.path.join(ROOT, "app", "src", "main", "res", "font", "amiri_quran.ttf")
FONT_LICENSE_PATH = os.path.join(ASSETS, "licenses", "amiri-OFL.txt")
LOCK_PATH = os.path.join(ROOT, "tools", "quran.lock.json")
REPORT_PATH = os.path.join(ROOT, "tools", "crosscheck-report.md")

# Tanzil download form, as used by https://tanzil.net/download/ (agree=true accepts the terms of use).
TEXT_URL = ("https://tanzil.net/pub/download/index.php?marks=true&sajdah=true&rub=true&alef=true"
            "&tatweel=true&quranType=uthmani&outType=txt-2&agree=true")
META_URLS = ["https://tanzil.net/res/text/metadata/quran-data.xml"]
AMIRI_RELEASE_API = "https://api.github.com/repos/aliftype/amiri/releases/latest"
CROSSCHECK_URLS = [
    ("quran.com API v4, text_uthmani", "https://api.quran.com/api/v4/quran/verses/uthmani", "text_uthmani"),
]

UA = {"User-Agent": "OneReaderQuran-data-fetch/1.0 (+GitHub Actions)"}


def get(url, tries=4):
    last = None
    for k in range(tries):
        try:
            req = urllib.request.Request(url, headers=UA)
            with urllib.request.urlopen(req, timeout=60) as r:
                return r.read()
        except Exception as e:  # noqa: BLE001
            last = e
            time.sleep(3 * (k + 1))
    raise RuntimeError(f"download failed: {url}: {last}")


def sha256(b):
    return hashlib.sha256(b).hexdigest()


def fail(msg):
    print(f"::error::{msg}")
    sys.exit(1)


def save(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(data)


def parse_text(raw):
    ayahs = []
    for line in raw.decode("utf-8").split("\n"):
        line = line.rstrip("\r").lstrip("﻿")
        if not line or line.startswith("#"):
            continue
        s, a, t = line.split("|", 2)
        ayahs.append((int(s), int(a), t))
    return ayahs


# Letters-only form used ONLY to compare two sources. It is never shown or stored in the app.
DROP = set("ـ۝۞۩ۥۦ")
FOLD = {"ٱ": "ا"}  # alef wasla -> alef


def skeleton(s):
    out = []
    for ch in s:
        if unicodedata.category(ch) in ("Mn", "Me", "Cf", "Zs", "Nd") or ch in DROP or ch.isspace():
            continue
        out.append(FOLD.get(ch, ch))
    return "".join(out)


def crosscheck(ayahs):
    lines = ["# Quran text cross-check", "",
             f"Run: {datetime.datetime.now(datetime.timezone.utc).isoformat(timespec='seconds')}", "",
             "Tanzil Uthmani text compared, ayah by ayah, with an independent copy. Only letters are compared:",
             "diacritics, pause marks, spaces and tatweel are removed from BOTH sides first, because the two",
             "sources encode those marks differently. Every difference listed here is reviewed by hand.", ""]
    ok_any = False
    for label, url, field in CROSSCHECK_URLS:
        try:
            data = json.loads(get(url))
            other = {v["verse_key"]: v[field] for v in data["verses"]}
        except Exception as e:  # noqa: BLE001
            lines += [f"## {label}", "", f"Not available: {e}", ""]
            continue
        ok_any = True
        diffs = []
        for s, a, t in ayahs:
            o = other.get(f"{s}:{a}")
            if o is None:
                diffs.append((s, a, "missing in second source", "", ""))
                continue
            mine = skeleton(t)
            theirs = skeleton(o)
            if mine != theirs:
                diffs.append((s, a, "letters differ", mine, theirs))
        extra = len(other) - len(ayahs)
        lines += [f"## {label}", "", f"Ayahs in second source: {len(other)} (Tanzil: {len(ayahs)}, difference {extra})",
                  f"Ayahs whose letters differ: {len(diffs)}", ""]
        for s, a, why, m, o in diffs[:400]:
            lines += [f"- {s}:{a} {why}", f"  - Tanzil: `{m}`", f"  - Other:  `{o}`"]
        lines.append("")
    if not ok_any:
        lines.append("No second source could be reached. The cross-check must be run again before a release.")
    return "\n".join(lines) + "\n"


def main():
    # 1. Quran text
    text = get(TEXT_URL)
    head = text[:400].decode("utf-8", "replace")
    if not head.lstrip("﻿").startswith("1|1|"):
        fail("Tanzil text download did not look like 'sura|aya|text'. First bytes: " + head.replace("\n", " | "))
    ayahs = parse_text(text)
    if len(ayahs) != 6236:
        fail(f"Tanzil text has {len(ayahs)} ayahs, expected 6236")
    save(TEXT_PATH, text)

    # 2. Metadata
    meta, meta_url = None, None
    for u in META_URLS:
        try:
            meta = get(u)
            meta_url = u
            break
        except Exception as e:  # noqa: BLE001
            print(f"metadata not at {u}: {e}")
    if meta is None or b"<sura " not in meta:
        fail("Could not download Tanzil metadata (quran-data.xml)")
    save(META_PATH, meta)

    # 3. Amiri Quran font, from the latest official release
    rel = json.loads(get(AMIRI_RELEASE_API))
    asset = next(a for a in rel["assets"] if a["name"].endswith(".zip"))
    z = zipfile.ZipFile(io.BytesIO(get(asset["browser_download_url"])))
    font_name = next(n for n in z.namelist() if n.endswith("/AmiriQuran.ttf") or n == "AmiriQuran.ttf")
    ofl_name = next(n for n in z.namelist() if n.endswith("OFL.txt"))
    font = z.read(font_name)
    save(FONT_PATH, font)
    save(FONT_LICENSE_PATH, z.read(ofl_name))

    # 4. Lock file
    lock = {
        "fetched_utc": datetime.datetime.now(datetime.timezone.utc).isoformat(timespec="seconds"),
        "files": {
            "app/src/main/assets/quran/quran-uthmani.txt": {"sha256": sha256(text), "source": TEXT_URL,
                                                             "license": "Tanzil Project, CC BY 3.0, verbatim copies only"},
            "app/src/main/assets/quran/quran-data.xml": {"sha256": sha256(meta), "source": meta_url,
                                                          "license": "Tanzil Project"},
            "app/src/main/res/font/amiri_quran.ttf": {"sha256": sha256(font), "source": asset["browser_download_url"],
                                                      "release": rel.get("tag_name"), "license": "SIL OFL 1.1"},
        },
    }
    with open(LOCK_PATH, "w", encoding="utf-8") as f:
        json.dump(lock, f, indent=2, ensure_ascii=False)
        f.write("\n")

    # 5. Independent cross-check (report only; reviewed by a person)
    with open(REPORT_PATH, "w", encoding="utf-8") as f:
        f.write(crosscheck(ayahs))
    print(open(REPORT_PATH, encoding="utf-8").read()[:3000])
    print("text sha256", sha256(text))


if __name__ == "__main__":
    main()
