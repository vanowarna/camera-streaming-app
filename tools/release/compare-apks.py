#!/usr/bin/env python3
"""Compare two APKs (or any zip files) and explain how they differ.

Usage: python3 -I tools/release/compare-apks.py first.apk second.apk

Exit code 0 when the files are byte-identical, 1 when they differ, 2 on usage errors.
When they differ it lists every entry that is missing, changed (content hash) or only
different in its zip metadata (timestamp, compression, permissions, order), so a
reproducibility failure points at the file that caused it (doc 12 §7).
"""

import hashlib
import sys
import zipfile


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def entries(path):
    """Returns {name: (content hash, metadata)} and the entry order."""
    result = {}
    order = []
    with zipfile.ZipFile(path) as archive:
        for info in archive.infolist():
            meta = (info.date_time, info.compress_type, info.external_attr, info.extra, info.comment)
            result[info.filename] = (sha256(archive.read(info)), meta)
            order.append(info.filename)
    return result, order


def main(argv):
    if len(argv) != 3:
        print(__doc__.strip().splitlines()[2], file=sys.stderr)
        return 2
    first, second = argv[1], argv[2]
    with open(first, "rb") as a, open(second, "rb") as b:
        data_a, data_b = a.read(), b.read()
    print(f"{first}: {len(data_a)} bytes, sha256 {sha256(data_a)}")
    print(f"{second}: {len(data_b)} bytes, sha256 {sha256(data_b)}")
    if data_a == data_b:
        print("IDENTICAL: the two files are byte-for-byte the same.")
        return 0

    print("DIFFERENT. Entries that explain it:")
    a, order_a = entries(first)
    b, order_b = entries(second)
    findings = []
    for name in sorted(set(a) | set(b)):
        if name not in b:
            findings.append(f"only in first:  {name}")
        elif name not in a:
            findings.append(f"only in second: {name}")
        elif a[name][0] != b[name][0]:
            findings.append(f"content differs: {name}")
        elif a[name][1] != b[name][1]:
            findings.append(f"zip metadata differs: {name}  {a[name][1]} != {b[name][1]}")
    if order_a != order_b and set(order_a) == set(order_b):
        findings.append("entry order differs")
    for line in findings:
        print(f"  {line}")
    if not findings:
        print("  every entry matches: the difference is in the zip structure (alignment, signing block)")
    print("For details run diffoscope on the two files.")
    return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv))
