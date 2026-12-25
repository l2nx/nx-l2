# The beast farm and the talent show on the script API, the older farm goes

## Why

Three more scripts under `ai/areas` still extend the old `Quest` classes (l2nx/nx-l2#384). Two of them are converted here, the third has no
place in High Five any more:

- `FeedableBeasts` is the farm of older chronicles. None of its beasts is in the spawn data and no script brings one; `BeastFarm` took their
  place. Half of `TamedBeast` in the server serves that script alone.
- In `BeastFarm`, which beast grows into which is spread over more than 100 lines that fill maps.
- `BeastFarm` creates the tamed beast itself and calls two quests by name, which make their own services for that call.
- The talent show is a chain of timers named "1" to "29"; a reader has to follow it link by link to learn what happens when.

## What Changes

- `FeedableBeasts` is deleted, and with it the half of `TamedBeast` only it used (design §3). Quigby stops selling the Old Golden Spice,
  the food of its beasts.
- `BeastFarm` and `TalentShow` are rewritten under their names as `Script`. `TalentShow` moves into a folder of its own before that.
- The slice `pet` gets `TamedBeasts`, which gives a player a tamed beast, and tells the fact `BeastTamed`. The quests 20 and 655 listen to it
  instead of being called (design §4).
- `Scenes` gets one method: an NPC becomes the target of a player (design §2).

Chances, numbers, places, lines and times stay as they are. Players notice one thing, the buy list of Quigby, and a game master one more
(design §7).

## Impact

- **Code:** `chronicles/high-five/scripts` (`ai/areas/BeastFarm`, `ai/areas/FantasyIsle/TalentShow`, the quests 20 and 655),
  `chronicles/high-five/server` (`pet`, `script/Scenes`, `TamedBeast`, `Hostility`).
- **Data, API, database, other repositories:** none.

## Out of scope

- The other old scripts of `ai/areas`: each group has a change of its own.
- What a tamed beast of `BeastFarm` does: how it follows, eats and uses its abilities stays as it is.
- Repairing what the old scripts do oddly: this change keeps it, a repair is a change of the game with an issue of its own.
- The NPCs, items and skills of the older farm: they are data of the client (design §3).
