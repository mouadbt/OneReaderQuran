#!/usr/bin/env python3
"""Turn Gradle / Kotlin errors in a build log into GitHub annotations, so they can be read
from the checks API without downloading the full log."""
import os
import re
import sys

log = open(sys.argv[1], encoding="utf-8", errors="replace").read().splitlines()
root = os.getcwd()
found = []
for line in log:
    m = re.match(r"^e: (?:file://)?(.+?):(\d+):(\d+) (.*)$", line)
    if m:
        path = os.path.relpath(m.group(1), root) if m.group(1).startswith("/") else m.group(1)
        found.append((path, m.group(2), m.group(4)))
for path, ln, msg in found[:9]:
    print(f"::error file={path},line={ln}::{msg}")
rest = [f"{p}:{l}: {m}" for p, l, m in found[9:60]]
# Other failures: Gradle's "What went wrong" block, lint and test failures.
block = []
for i, line in enumerate(log):
    if "What went wrong" in line or re.search(r"(FAILED|Error:|error:|Exception)", line):
        block.extend(log[i:i + 6])
    if len(block) > 80:
        break
summary = rest + ["----"] + block[:80]
if summary:
    print("::error title=Build log excerpt::" + "%0A".join(s.replace("%", "%25") for s in summary))
