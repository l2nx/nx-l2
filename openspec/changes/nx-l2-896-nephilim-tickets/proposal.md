# The Nephilim posting tickets of every castle can be placed

## Why

The mercenary manager of every castle sells two Nephilim posting tickets, for 3,000,000 and 6,000,000 adena. `MercTicketManager` knows the
castle of these tickets only for Gludio and answers "no castle" for those of the other eight, so their lords pay and are always refused
with "Mercenaries cannot be positioned here" (l2nx/nx-l2#896). The table of the manager already holds the castle of every ticket; one
condition hides it.

## What Changes

- A Nephilim ticket belongs to the castle whose manager sells it, like every other posting ticket: its lord places it there, and on the
  ground it is a ticket of that castle (only the lord picks it up, a pet does not).
- The two Nephilim mercenaries (NPC 35060 and 35061) become defenders in the datapack, like the other fifty mercenaries. They are of the
  type `Folk` today: a hired one stands in the siege, attacks nobody and takes no damage, in Gludio already. Without this the lords of
  the other eight castles would pay for a mercenary that does nothing.

> 🤖 Machine decision, 2026-12-25: no delta spec. No capability holds the posting tickets yet, and the change adds no rule: it makes the
> eight castles follow the rule the other tickets and the price lists already follow. Not validated by a human.

## Impact

- **Code:** `chronicles/high-five/server` (`siege/MercTicketManager` and its test).
- **Data:** the type of two NPCs in `data/stats/npcs/35000-35099.xml`. No file format changes.
- **API, database, other repositories:** none.

## Out of scope

- The table of the tickets as a datapack file: a design of its own (change `nx-l2-895-code-quality-rules`, design §6).
- Whether a Nephilim may be posted under every seal of the Seven Signs: the check of the item handler stays as it is.
