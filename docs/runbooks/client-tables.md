---
topic: Products
checked: no
---

# How to check the server's tables against the client's texts

**When you need it:** `NpcStringId` or the client build has changed.

**Result:** the list of NPC strings the 557 client shows differently than High Five (`P557NpcStrings`) matches the client.

**Who can do it:** anyone with a clone of this repository and the files of their own client.

**Downtime:** none, the script works on files. **Time:** not measured.

## Before you start

What the server knows about a client's own texts is checked against the client's files. They are not part of this repository: decode them
from your own client. `<NpcString-e.txt>` below is the path of the decoded file.

## Steps

1. Compare the list with the client:

   ```sh
   python tools/protocol/npc-strings.py <NpcString-e.txt>
   ```

   The script exits with 1 when they differ.

2. If they differ, renew the list with `--write`:

   ```sh
   python tools/protocol/npc-strings.py --write <NpcString-e.txt>
   ```

## Verification

Step 1 run again exits with 0.

## Rollback

`--write` changes only the list in `P557NpcStrings.java`: revert that file.

## How it works

Design: [spec 008 §8](../specs/008-network.md#8-ports-and-protocol-adapters).
