# Design

Eight tasks, each on files of its own and in any order among themselves. Each comes after the change that touches the same file, and is
designed on the code that change leaves. Each repair sits where the fault is and adds no abstraction. Every test of a repair is red before it.

## 1. The recipe of quest 503 can be learned (#915)

**Wrong.** The item 14854, "Recipe - Spiteful Soul Energy", names no handler. `UseItemHandler.use` finds none and answers with a cancelled
action, so a click does nothing and says nothing. Of all items with an entry in `Recipes.xml` it is the only one without the handler.

The quest can still be finished without the recipe, since its monsters also bring the energy itself. The recipe is a help that does not work.

**Repair.** The item gets the line the others have: `<set name="handler" val="Recipes" />`. The handler finds the recipe by the id of the item.
Recipe 936 stays a common one.

**Test.** New `RecipeItemsTest`: every item that a `recipeId` of `Recipes.xml` names has the handler `Recipes`. It reads the files as they
are, with `IXmlReader.parseXml`, as `DatapackSchemasTest` does, and builds no item. Red before, for 14854 alone.
`SpitefulSoulRecipeTest` is not changed.

**Rejected.** A handler taken from `recipe_id` or from `default_action` when the item names none: a second rule for one item of a thousand.

**Noticed.** Who clicks the recipe learns it, or reads why not, as with every other recipe.

## 2. Quest 230: every opponent can win (#916)

**Wrong.** When a servitor dies in a duel, the script asks for the crystal "in progress" of the third duel (3371), whichever opponent has
killed the servitor. For the other five duels nothing happens: the summoner goes on saying "We are in the midst of battle!". The conversion
of the script (`nx-l2-384-npc-scripts`, design §5) keeps this on purpose, as a constant of its own.

The second fault of the issue, the failure in the log when another NPC has killed the servitor, is gone with the conversion.

**Repair.** In `Q00230_TestOfTheSummoner.lost`, condition 3 asks for the crystal "in progress" of the row of `DUELISTS` that belongs to the
killer. The constant for 3371 and its line go. All the rest stays: the distance of 1,500, one Crystal of Defeat of that row, and its crystals
"in progress" and "starting" go.

**Test.** `Q00230_TestOfTheSummonerTest`:

- for each of the six opponents: a player with the crystal "in progress" of this duel loses it and gets the Crystal of Defeat of this duel. Red
  before for five of them;
- after it the summoner opens the page `-05`. Red before for the same five;
- the crystal of a duel with somebody else, 3371 too, does not count: the bag stays as it is. For 3371 red before.

The cases that hold the slip, "another duel without 3371 and with it", go.

**Rejected.** To ask for any crystal "in progress": the player would lose a duel against somebody who is not the opponent of it.

**Noticed.** The summoner speaks of the defeat, whichever of the six it was, and offers the rematch of its page.

## 3. Only a Sin Eater speaks like one (#917)

**Wrong.** The timer of the lines belongs to the owner. When a minute is over it lets "the summon of the player" speak, whichever that is, and
goes on for as long as the player has any.

**Repair.** In the look once a minute of `SinEater`: the summon of the player is a Sin Eater (12564), so it may speak; it is another one or there
is none, so the timer ends. The next Sin Eater that appears begins a new one, by the code that is there.

A Sin Eater that comes back within the minute still goes on with the minute of the one before, as today.

**Test.** `SinEaterTest`: a Sin Eater goes, another summon is there when the minute is over: it says nothing, and nothing after more minutes
either. Red before. A Sin Eater that is called after that speaks a minute later, and only once a minute. The case that holds the old
behaviour, "another summon after a minute", becomes the first of these.

**Rejected.** A timer that belongs to the summon: `Timers` knows an NPC and a player, and the conversion has decided against a life for
summons (`nx-l2-384-npc-scripts`, design §2). One question more is enough.

**Noticed.** No other pet or servitor says "I need a drink".

## 4. Only the Divine Beast goes with the shape (#918)

**Wrong.** Every two seconds `DivineBeast` asks whether the owner still has the shape 258, and sends away the servitor the player has at that
moment. After a quick change that is a new one, which has nothing to do with the shape.

**Repair.** Each look asks first whether the summon of the player is a Divine Beast (14870). It is not, or there is none: the looks end and
nobody is sent away. It is one and the player is not in the shape 258: the looks end and it goes. The question replaces
`Player.hasServitor`.

**Test.** `DivineBeastTest`: the owner leaves the shape and has another servitor before the next look: that one stays, and the looks have ended.
Red before. A Divine Beast that is called later is watched again. The case "another servitor before the next look goes too" becomes the first
of these.

**Rejected.** The looks remember the beast they began with: one that is called again before the next look is another beast, and the looks would
have to change over to it. The id of the kind answers both.

**Noticed.** The new servitor stays.

## 5. The Rift Posts (#919, #920)

### 5.1 The link to the Blood Offering

**Wrong.** `Festival` compares the place of an NPC in a list with the ids of the priests, so it never finds one and always opens `oracle1.htm`.
The conversion (`nx-l2-384-siege-npc-scripts`, design §5) remembers the id of the NPC itself, and keeps the page for everybody.

**Repair.** `Festival` asks who is remembered:

- one of the 11 priests of Dawn: to the Oracle of Dawn, "inside";
- one of the 11 priests of Dusk: to the Oracle of Dusk, "inside";
- anybody else or nobody: `oracle1.htm`, as today. "Perhaps the priest could help you" is meant for them.

The two places are those the priests lead to, and one method serves both. No page and no sound, as the old class has it in these two branches.
The priest stays remembered: the Festival Guide there needs it for the way back.

### 5.2 The way back

**Wrong.** A Rift Post sends the player back and leaves "inside" as it was. Who has come through a priest was "inside" since then and stays so
in the town: no bookmarks, and a dungeon that closes sends the player to a town.

The issue expects that nobody who is back is "inside". The data say otherwise for a part of the 64 places:

| Who led in | Place of the return |
| --- | --- |
| 22 priests | a town: outside |
| 14 ziggurats at the entrances (31095 to 31102, 31114 to 31119) | before the entrance: outside |
| 14 Dimensional Gate Keepers (31494 to 31507) | in a necropolis or a catacomb, where the entrance leads to: inside |
| 14 ziggurats at the exits (31103 to 31110, 31120 to 31125) | in a necropolis or a catacomb: inside |

The teleporters of the ziggurats show it (`data/teleporters/dungeon`): an entrance leads to the place of the keeper, an exit leads out.

**Repair.** The way back sets "inside" by the place: true for the 28 keepers and ziggurats at the exits, false for the others. The table of the
64 NPCs, which gives each its place, says which is which. All ways of `Return` take a row of it, so the place and "inside" always belong
together. Pages and places stay.

> 🤖 Machine decision, 2026-12-25: "inside" follows the place of the return, instead of false in every case as the issue expects. 28 of the
> 64 places lie in a dungeon of the Seven Signs. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: one rule for the whole event `Return`, instead of a repair of the Rift Post alone. It is one question with
> one answer. Not validated by a human.

**Test.** `OracleTeleportTest`:

- each of the 22 priests, then `Festival` at a post: the oracle of this priest, inside, no page. Red before;
- `Festival` after a keeper, after a ziggurat, and with nobody remembered: `oracle1.htm`, no teleport;
- after `Festival` the Festival Guide sends the player back to the town of the priest;
- all 64 places, with the player "inside" and not "inside" before: afterwards inside exactly for the 28, whichever way of `Return` is taken.
  Red before.

The cases of the conversion that hold the old behaviour go: `Festival` at a post opens `oracle1.htm` for everybody, and a post leaves "inside"
as it is.

**Rejected.**

- False in every case: wrong for 28 of the 64 places.
- To ask the zones whether a place lies in such a dungeon: no zone knows it. Nothing but this mark says who is inside, and whoever leads a
  player in or out sets it, as `DungeonGatekeeper` does. The zones without bookmarks (`no_bookmark.xml`) hold the 28 places, but 11 of the 14
  places before an entrance as well.

**Noticed.** The link works for who came through a priest. Back in the town a player can use bookmarks again.

## 6. The items of a game master (#922)

### 6.1 Every piece is enchanted

**Wrong.** `AdminCreateItem.createItem` with an enchant level gives all pieces at once and enchants the one that `ItemTransfers.give` answers
with. Of three swords two stay at +0.

**Repair.** An item that does not stack is given piece by piece, and each piece gets the level by the rule that is there: enchantable, and not
above the highest level of the scrolls when the setting says so. `isCreatable` allows ten such pieces at most. An item that stacks is given at
once, as today. The texts stay and come once: how many arrived, and that an item cannot be enchanted.

**Test.** `AdminCreateItemTest`: three swords +5, all three have +5, and a sword of the same kind that was there before keeps its level. Red
before. The setting for the highest level is off in it, so that no file of the scrolls is read; the test holds the lock
`GameSettings.ENCHANT`. That three pieces are told as three is held already.

**Rejected.**

- `ItemTransfers.transfer` with its `onMade`, which hands over each piece: it refuses a full bag, and this command never does.
- Another answer of `ItemTransfers.give`: all its other callers want one item.

### 6.2 Who got the whole gift is served

**Wrong.** `giveToAll` takes a player for not served when the adena stand at the limit afterwards, also when all of the gift arrived.

**Repair.** It counts as `createItem` does since #900: `countHeld` before and after. Less arrived than was given: not served. `isAtTheLimit`
goes. The plain `createItem` and `giveToAll` share one method that gives and answers with what arrived.

**Test.** `AdminCreateItemTest`, `//give_item_to_all` with 400 adena: a bag with room for exactly 400 is served and its owner gets the message. Red
before. A bag with room for 399, and one with no room, are not served and get no message. `CrowdCommandsTest` plays this command with players
that have no bag: they get one.

**Rejected.** To compare the room for adena with the gift beforehand: a second way to ask what `countHeld` answers.

**Noticed.** Game masters get what they asked for, and the audit names only who missed something. The command looks through the bag of each
player twice, in the portions of `Crowd`.

## 7. The announcement of a won fight (#924)

**Wrong.** In `Death.honour` the text of a murder names the player behind the killer, the text of a victory names the killer itself, so a
servitor.

**Repair.** The name is found once, before the two texts: the player behind the killer, or the killer itself when there is none, which is a
fake player. Both texts use it.

**Test.** `DeathTest`: a servitor kills, once a player with a flag and once a player without: the text names the owner. With the flag red before.

**Noticed.** The text names a player where it named a servitor.

## 8. A moved spawn point stays in its instance (#925)

**Wrong.** `Spawn.setLocation` copies the whole place, its instance id included. The scripts pass places without an instance, that is 0. The
spawn of a monster in a dungeon says "open world" then, and whoever sends the monster back to its spawn point, as `WorldRegion.stopAI` does,
sends it out of the dungeon.

**Repair.** `Spawn.setLocation` takes the coordinates and the heading, and keeps the instance id of the spawn: it calls `super.setLocation` as
today and sets the id it had before again. The rest of the method stays. The line above the method says so.
The instance of a spawn is set by `setInstanceId` alone. `Location.setLocation` is not changed: others copy a place with it.

All callers were read:

| Caller | After the repair |
| --- | --- |
| Lematan (`PailakaDevilsLegacy`), the knights of the Ice Queen (`IceQueensCastleBattle`) | their spawn stays in the dungeon |
| `Shadai`, and by `Spawns.moveSpawnPoint` Celtus, Orfen, the NPCs of `RandomSpawn` | nothing changes: spawn and place are in the open world |
| `HellboundSpawns`, the towers of `Siege` | nothing changes: a new spawn in the open world, a place without an instance |

`Spawn.initializeNpc` does not come here: for a spawn with a territory it calls `Location.setLocation` itself. Only `SpawnData` makes such
spawns, all of them in the open world.

No caller moves a spawn into another instance.

**Test.** `SpawnTest`: a spawn of the instance 7 is moved to a place that names the instance 5, and to one that names none: coordinates and heading
are those of the place, the instance is 7. Red before. It replaces `setLocation_shouldCopyCoordinatesHeadingAndInstance`.

**Rejected.**

- The scripts pass their instance: three places today, and the next script forgets it again.
- `WorldRegion.stopAI` passes the instance of the monster: others send an NPC to its spawn point too, and the spawn would still be wrong.

**Noticed.** Lematan and the knights stay in the dungeon when nobody is near them.

## Open questions

None.
