#!/usr/bin/env python3
"""Download the Quran text, its metadata and the Quran font from their official sources.

Runs in GitHub Actions (see .github/workflows/fetch-quran-data.yml). Files are saved
byte for byte as served. Nothing here edits the Quran text. The SHA-256 of every file
goes into tools/quran.lock.json, and verify_quran.py checks it on every build.

Sources:
  - Quran text shown in the app: King Fahd Glorious Qur'an Printing Complex (KFGQPC), Hafs text v18
    and its font (https://qurancomplex.gov.sa/en/techquran/dev/), from the public mirror
    github.com/thetruetruth/quran-data-kfgqpc. Free to use; must not be changed or sold.
    Two gates before anything is saved:
      * every ayah must be identical to quran.com's copy of the same KFGQPC text (text_qpc_hafs);
      * the font must be byte for byte the copy quran.com serves.
    tools/quran_assets.py then builds app/src/main/assets/quran/hafs.tsv from it.
  - Standard-Unicode copy of the text, used only when the user copies or shares an ayah:
    Tanzil Project, Uthmani script (Hafs), https://tanzil.net  (CC BY 3.0, verbatim only)
  - Surah names and hizb quarters that begin a surah: Tanzil Project metadata
  - Font for surah names: Amiri Quran, https://github.com/aliftype/amiri  (SIL Open Font License 1.1)
"""
import datetime
import hashlib
import io
import json
import os
import re
import sys
import time
import urllib.request
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
TEXT_PATH = os.path.join(ASSETS, "quran", "quran-uthmani.txt")
META_PATH = os.path.join(ASSETS, "quran", "quran-data.xml")
FONT_PATH = os.path.join(ROOT, "app", "src", "main", "res", "font", "amiri_quran.ttf")
FONT_LICENSE_PATH = os.path.join(ASSETS, "licenses", "amiri-OFL.txt")
LOCK_PATH = os.path.join(ROOT, "tools", "quran.lock.json")
KFGQPC_JSON_PATH = os.path.join(ROOT, "tools", "kfgqpc", "hafsData_v18.json")
KFGQPC_FONT_PATH = os.path.join(ROOT, "app", "src", "main", "res", "font", "kfgqpc_hafs.ttf")
HAFS_TSV_PATH = os.path.join(ASSETS, "quran", "hafs.tsv")
KFGQPC_REPORT_PATH = os.path.join(ROOT, "tools", "kfgqpc-check.md")

# Tanzil download form, as used by https://tanzil.net/download/ (agree=true accepts the terms of use).
TEXT_URL = ("https://tanzil.net/pub/download/index.php?marks=true&sajdah=true&rub=true&alef=true"
            "&tatweel=true&quranType=uthmani&outType=txt-2&agree=true")
META_URLS = ["https://tanzil.net/res/text/metadata/quran-data.xml"]
AMIRI_RELEASE_API = "https://api.github.com/repos/aliftype/amiri/releases/latest"
KFGQPC_MIRROR = "https://raw.githubusercontent.com/thetruetruth/quran-data-kfgqpc/main/hafs"
KFGQPC_JSON_URL = KFGQPC_MIRROR + "/data/hafsData_v18.json"
KFGQPC_FONT_URL = KFGQPC_MIRROR + "/font/hafs.18.ttf"
# Second copies, used only to check the ones above.
QURAN_COM_QPC_URL = "https://api.quran.com/api/v4/quran/verses/qpc_hafs"
QURAN_COM_FONT_URL = ("https://raw.githubusercontent.com/quran/quran.com-frontend-next/production/public/fonts/"
                      "quran/hafs/uthmanic_hafs/UthmanicHafs1Ver18.ttf")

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


def comparable(t):
    """Whitespace (space or no-break space) collapsed and the ayah number at the end removed.
    Used ONLY to compare two copies of the KFGQPC text; every other character must be identical."""
    t = re.sub(r"[\s\u00a0]+", " ", t).strip()
    return re.sub(r" ?[\u0660-\u0669]+$", "", t).strip()


def check_kfgqpc_text(data, qcom):
    """Returns (report lines, number of ayahs that differ). Differences only in the ۞ quarter sign
    are listed but not counted, because the hizb quarters are checked against Tanzil separately."""
    other = {v["verse_key"]: v["text_qpc_hafs"] for v in qcom["verses"]}
    diffs, rub_only = [], []
    for v in data:
        key = f'{v["sora"]}:{v["aya_no"]}'
        o = other.get(key)
        mine = comparable(v["aya_text"])
        if o is None:
            diffs.append((key, mine, "(missing)"))
            continue
        theirs = comparable(o)
        if mine == theirs:
            continue
        if mine.replace("۞", "").strip() == theirs.replace("۞", "").strip():
            rub_only.append(key)
        else:
            diffs.append((key, mine, theirs))
    lines = [f"- Ayahs in quran.com copy: {len(other)} (KFGQPC file: {len(data)})",
             f"- Ayahs that differ: {len(diffs)}",
             f"- Ayahs that differ only in the ۞ sign: {len(rub_only)} {' '.join(rub_only[:40])}", ""]
    for key, m, o in diffs[:30]:
        lines += [f"- {key}", f"  - KFGQPC file: `{m}`", f"  - quran.com:   `{o}`",
                  "  - code points: " + " ".join(f"{ord(c):04X}" for c in m),
                  "  - code points: " + " ".join(f"{ord(c):04X}" for c in o)]
    return lines, len(diffs) + max(0, len(data) - len(other))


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

    # 4. King Fahd Complex text and font (shown in the app), each checked against quran.com's copy
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import quran_assets  # noqa: E402

    kjson = get(KFGQPC_JSON_URL)
    data = json.loads(kjson.decode("utf-8"))
    qcom = json.loads(get(QURAN_COM_QPC_URL))
    report, bad = check_kfgqpc_text(data, qcom)
    kfont = get(KFGQPC_FONT_URL)
    qfont = get(QURAN_COM_FONT_URL)
    font_same = sha256(kfont) == sha256(qfont)
    report = ["# King Fahd Complex text check", "",
              f"Run: {datetime.datetime.now(datetime.timezone.utc).isoformat(timespec='seconds')}", "",
              f"Text: {KFGQPC_JSON_URL}", f"compared ayah by ayah with {QURAN_COM_QPC_URL}.",
              "Only spaces and the ayah number at the end are ignored; every letter and mark must be identical.", ""] \
        + report + ["", f"Font: {KFGQPC_FONT_URL}", f"sha256 {sha256(kfont)}",
                    f"quran.com copy ({QURAN_COM_FONT_URL}): sha256 {sha256(qfont)}",
                    f"Identical: {'yes' if font_same else 'NO'}", ""]
    os.makedirs(os.path.dirname(KFGQPC_REPORT_PATH), exist_ok=True)
    with open(KFGQPC_REPORT_PATH, "w", encoding="utf-8") as f:
        f.write("\n".join(report))
    print("\n".join(report)[:6000])
    if bad:
        fail(f"KFGQPC text differs from quran.com's copy in {bad} ayahs; nothing saved. See the log above.")
    if not font_same:
        fail("KFGQPC font differs from quran.com's copy; nothing saved.")
    try:
        tsv = quran_assets.build(kjson, meta)
    except quran_assets.DataError as e:
        fail(f"KFGQPC data: {e}")
    save(KFGQPC_JSON_PATH, kjson)
    save(KFGQPC_FONT_PATH, kfont)
    save(HAFS_TSV_PATH, tsv)

    # 5. Lock file
    kfgqpc_terms = ("King Fahd Glorious Qur'an Printing Complex: free to use; must not be modified or sold "
                    "(https://qurancomplex.gov.sa/en/techquran/dev/)")
    lock = {
        "fetched_utc": datetime.datetime.now(datetime.timezone.utc).isoformat(timespec="seconds"),
        "files": {
            "app/src/main/assets/quran/hafs.tsv": {
                "sha256": sha256(tsv), "source": "built by tools/quran_assets.py from tools/kfgqpc/hafsData_v18.json",
                "license": kfgqpc_terms},
            "tools/kfgqpc/hafsData_v18.json": {"sha256": sha256(kjson), "source": KFGQPC_JSON_URL,
                                               "checked_against": QURAN_COM_QPC_URL, "license": kfgqpc_terms},
            "app/src/main/res/font/kfgqpc_hafs.ttf": {"sha256": sha256(kfont), "source": KFGQPC_FONT_URL,
                                                      "checked_against": QURAN_COM_FONT_URL, "license": kfgqpc_terms},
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
    print("hafs.tsv sha256", sha256(tsv))
    print("tanzil text sha256", sha256(text))


if __name__ == "__main__":
    main()
