#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2026 L2NX contributors
# SPDX-License-Identifier: Apache-2.0
"""Finds the NPC strings of the High Five content that mean something else in the 557 client.

Usage: npc-strings.py [--write] <the English NpcString table of the client, decoded to text>

Compares every string of NpcStringId with the client's one under the same id. An id is listed when the client lacks it,
its parameters differ, or the texts are less than 60 % alike. Without --write only compares the list in P557NpcStrings
with the result and exits with 1 when they differ. The client's table is not part of this repository.
"""

import re
import sys
import textwrap
from difflib import SequenceMatcher
from pathlib import Path

HIGH_FIVE = Path(__file__).resolve().parents[2] / "chronicles/high-five/server/src/main/java/app/l2nx/highfive"
STRINGS = HIGH_FIVE / "chat/NpcStringId.java"
LIST = HIGH_FIVE / "network/protocol/p557/mapper/P557NpcStrings.java"
ALIKE = 0.6

ENTRY = re.compile(
    r'@ClientString\(\s*id = ([\d_]+),\s*message =\s*((?:"(?:[^"\\]|\\.)*"\s*\+?\s*)+)\)\s*public static NpcStringId\s'
)
LIST_BLOCK = re.compile(r'(Stream\.of\("""\n)(.*?)(\n\s*""")', re.S)


def high_five_strings():
    source = STRINGS.read_text(encoding="utf-8")
    strings = {
        int(id_.replace("_", "")): re.sub(r"\\(.)", r"\1", "".join(re.findall(r'"((?:[^"\\]|\\.)*)"', literals)).replace("\\n", " "))
        for id_, literals in ENTRY.findall(source)
    }
    if len(strings) != source.count("@ClientString("):
        sys.exit(f"Read {len(strings)} of {source.count('@ClientString(')} strings of {STRINGS.name}")
    return strings


def client_strings(path):
    raw = path.read_bytes()
    text = raw.decode("utf-16" if raw[:2] in (b"\xff\xfe", b"\xfe\xff") else "utf-8", errors="replace")
    strings = {int(id_): string for id_, string in re.findall(r"\bstringID=(\d+)\s+string=\[(.*?)\](?:\t|\r?$)", text, re.M)}
    if not strings:
        sys.exit(f"No 'stringID=<id> string=[<text>]' entries in {path}")
    return strings


def same_line(ours, theirs):
    if theirs is None or sorted(re.findall(r"\$s\d", ours)) != sorted(re.findall(r"\$s\d", theirs)):
        return False
    ours, theirs = (re.sub(r"[^a-z0-9$]", "", text.replace("\\n", " ").lower()) for text in (ours, theirs))
    return ours == theirs or SequenceMatcher(None, ours, theirs).ratio() >= ALIKE


def main(arguments):
    write = "--write" in arguments
    paths = [argument for argument in arguments if argument != "--write"]
    if len(paths) != 1:
        sys.exit(__doc__)
    client = client_strings(Path(paths[0]))
    found = {id_ for id_, text in high_five_strings().items() if not same_line(text, client.get(id_))}
    source = LIST.read_text(encoding="utf-8")
    listed = {int(id_) for id_ in LIST_BLOCK.search(source).group(2).split()}
    print(f"{len(found)} ids, missing in the list: {sorted(found - listed)}, not needed there: {sorted(listed - found)}")
    if write:
        lines = textwrap.indent(textwrap.fill(" ".join(map(str, sorted(found))), 100), " " * 12)
        LIST.write_text(LIST_BLOCK.sub(lambda m: m.group(1) + lines + m.group(3), source, count=1), encoding="utf-8", newline="\n")
    elif found != listed:
        sys.exit(1)


if __name__ == "__main__":
    main(sys.argv[1:])
