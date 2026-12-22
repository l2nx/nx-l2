# Client tables

What the server knows about a client's own texts is checked against the client's files, which are not part of this
repository: decode them from your own client and pass the path.

| What                                                                           | Check                                                                               |
| ------------------------------------------------------------------------------ | ----------------------------------------------------------------------------------- |
| NPC strings the 557 client shows differently than High Five (`P557NpcStrings`) | `python tools/protocol/npc-strings.py <NpcString-e.txt>`; `--write` renews the list |

Run it after a change of `NpcStringId` or of the client build. Design:
[spec 008 §8](../specs/008-network.md#8-ports-and-protocol-adapters).
