# Design

Eleven tasks, one for each behaviour. Each repair sits where the fault is and adds no type. Each has a test that is red before it, and is designed on
the code that the changes before it leave.

## 1. Commands of a game master (#963)

### 1.1 `//spawnat` and `//circlespawn` of a raid boss

**Wrong.** `//spawn` asks `refusesRaidBoss`: a boss that `RaidBossSpawnManager` knows, alive or waiting for its respawn, is refused, and so is more than
one of a kind. The other two do not ask. They bring a boss beside the one that is there, `//circlespawn` a whole circle. The manager keeps one state for each
number, so the death of the second boss changes the respawn of the first.

**Repair.** In `AdminSpawn` both commands ask `refusesRaidBoss` before anybody comes: `//spawnat` with the count 1, `//circlespawn` with its own count, after
"NPC not found.". A refused command does not touch the manager: a boss that waits keeps its date.

> 🤖 Machine decision, 2026-12-26: the refusal alone, instead of a boss that is handed to its manager as by `//spawn`. 156 of the 344 raid bosses are unknown
> to the manager, and dungeons and scripts bring many of them. Once it knows such a number, it takes the death of each of them for that of its own boss. Not
> validated by a human.

**Test.** `AdminSpawnTest`: for `//spawnat` and for `//circlespawn` with the count 1, a boss the manager knows is refused with the line of `//spawn`, and nobody
comes. `//circlespawn` with the count 3 is refused with "There can be only one". Red before. One boss that the manager does not know comes as today.

**Noticed.** A boss that the manager does not know can still be brought again, one with each command.

### 1.2 `//summon` with more than one space

**Wrong.** `AdminSummon` splits the command at each single space. Two spaces make an empty word, which is no number.

**Repair.** It splits at any number of spaces.

> 🤖 Machine decision, 2026-12-26: the command does what was meant, instead of an answer with the usage. `//spawn`, `//list_spawns` and
> `//list_positions` take any number of spaces. Not validated by a human.

**Test.** `AdminSummonTest`: ` 57` and `57  2` call the command of the item. Red before.

### 1.3 The usage of the commands that give items

**Wrong.** `//create_item`, `//create_coin` and `//give_item_target` wait for a `StringIndexOutOfBoundsException` to show their usage. `substring` at the
length of a word gives an empty text and throws nothing. `//give_item_to_all` reads its numbers without a guard: a word ends in "Exception during
execution", and without an argument it looks for the item 0.

**Repair.** In `AdminCreateItem`:

- the first three answer with their usage when the number of arguments is none they know: none at all, and for `//create_coin` and `//give_item_target`
  more than two. The three `catch` blocks that never ran go. The page opens as before, and a word instead of a number is answered as before;
- `//give_item_to_all` answers with "Usage: //give_item_to_all <itemId> [amount]" when an argument is missing, is no number or is one too many, and
  gives nothing.

**Test.** `AdminCreateItemTest`: each of the four without an argument and with a space only, the last three with an argument too many, and
`//give_item_to_all sword` and `57 many`: the usage, and no item for anybody. Red before.

**Noticed.** The button "Item" of the main menu with an empty field opens the page, and the usage stands in the chat.

### 1.4 `//territory_war_start` during a war

**Wrong.** The command sets the beginning to now, whatever runs. During a war no second one begins, but the end is reckoned from the beginning: the war
lasts its whole length again, and nobody is told.

**Repair.** `AdminTerritoryWar` asks `isTWInProgress` first and says "A territory war is in progress already." It changes nothing then. That is the
counterpart of what `//territory_war_end` says without a war.

**Test.** `AdminTerritoryWarTest`: during a war the line, and the beginning stays. Red before. Without a war the beginning is now, as today.

## 2. The territory war

Designed on the code that `nx-l2-956-bug-repairs-5` (§2) leaves in `TerritoryWarManager`.

### 2.1 The countdown says the time that is left (#963)

**Wrong.** With more than an hour left `ScheduleEndTWTask` says "2 hours". That is right for the shipped length only, and also wrong for a war of that
length which the server takes up after a restart.

**Repair.** The time that is left is rounded up to whole minutes, for the first message comes a second after the beginning. When these are whole hours,
the message for hours names them. Otherwise the message for minutes does. The later steps stay.

> 🤖 Machine decision, 2026-12-26: a war of 90 minutes ends "in 90 minutes", instead of in one hour or two. The client has a message for both, and the
> steps below an hour use the one for minutes. Not validated by a human.

**Test.** `TerritoryWarManagerTest`: the first message of a war of 2 hours, of 3 hours and of 90 minutes, and of one of 2 hours that is taken up with 83
minutes left. All but the first red before.

### 2.2 The death of an outpost (#966)

**Wrong.** `SiegeFlag.die` tells the war that the flag of the clan is gone. In a territory war the outpost of a clan is a `SiegeFlag` too. When a game
master kills it, the entry of the other flag goes: the end of the war does not take that flag away, and it stands until the restart of the server. The clan
restarts at its outpost, never at this flag, so no way back is lost.

**Repair.** `removeClanFlag` gets the flag that has died, and takes the entry away only when it is that one.

**Test.** New `SiegeFlagTest`: a clan has a flag and an outpost in a war. The outpost dies: the war still knows the flag. Red before. The flag dies: it
knows none.

## 3. Two small faults (#964)

### 3.1 A look fits its part

**Wrong.** `CollectedLooks.give` takes off whatever is worn in the slot and gives it the look. Several parts share a slot: one hand and two hands, a
chest piece, full armor and formal wear, hair and all of the hair.

**Repair.** `give` asks first for the item in the slot (`Inventory.getPaperdollItemByBodyPart`). When there is none, or its part is another one, the
answer is `NOTHING_WORN`, and the player reads "No item equipped in this slot." Nothing is taken off and nothing is paid.

> 🤖 Machine decision, 2026-12-26: the line that is there, instead of a new one in four languages. For the part the player has chosen nothing is worn. Not
> validated by a human.

> 🤖 Machine decision, 2026-12-26: `remove` still takes the look off whatever is worn in the slot. An item that has got a wrong look before must be able
> to lose it. Not validated by a human.

**Test.** `CollectedLooksTest`: a look for two hands on an item for one, full armor on a chest piece, formal wear on full armor, all of the hair on
hair, and each the other way round: `NOTHING_WORN`, the item stays on with its own look, and the price is not taken. Red before. `remove` takes a look for
two hands off an item for one.

**Noticed.** An item that has got a wrong look before keeps it until the player takes it off, for the usual price and by the page of either part, or gives the
item a look of its own part.

### 3.2 Recipes that say nothing

**Wrong.** 98 items of the type `RECIPE` have neither a handler nor an entry in `Recipes.xml`. `UseItemHandler` finds no handler and is silent. 47 of
them are in the lists of the shop NPC 50010, which the owner of a server can place, and in the shop of a game master.

**Repair.** Each gets the line the other recipes have: `<set name="handler" val="Recipes" />`. The handler finds no recipe and says `RECIPE_UNKNOWN`: "Nobody
knows this recipe yet. It was not used."

| File | Items |
|---|---|
| `01800-01899.xml` | 1809 to 1813, 1815, 1816, 1818 to 1824, 1826 to 1828 |
| `02200-02299.xml` | 2245 |
| `05300-05399.xml` | 5372 to 5379, 5384 to 5391, 5396 to 5399 |
| `05400-05499.xml` | 5400 to 5403, 5408 to 5415, 5454, 5455 |
| `05700-05799.xml` | 5741 to 5756 |
| `08500-08599.xml` | 8554 |
| `09400-09499.xml` | 9498, 9499 |
| `09500-09599.xml` | 9500 to 9513 |
| `09900-09999.xml` | 9976 to 9984, 9988 to 9990 |
| `10100-10199.xml` | 10116 |

> 🤖 Machine decision, 2026-12-26: a line for each item, instead of a handler taken from its type or its action. 1012 recipes name their handler in this
> way, and a second rule would hide the next one that is missing. Not validated by a human.

**Test.** `RecipeItemsTest`: every item of the type `RECIPE` has the handler. Red before, for these 98.

## 4. The last film of the Necropolis (#965)

Designed on the script that `nx-l2-956-bug-repairs-5` (§5) leaves.

**Wrong.**

- The way back, 27 seconds after the last film has begun, is a timer of the player. A logout ends it, and who comes back has to walk.
- `Movies.play` does nothing for a player who watches another film. A talk with the gatekeeper in the second before the last film shows the first one, and
  the last one is lost.

**Repair.** In `SSQDisciplesNecropolisPast`:

- **The film** waits also while the player watches another (`Movies.isWatching`), as it waits for the end of a teleport. It comes within a second after
  the other has ended.
- **The way back** belongs to the run (`necropolis.timers`). It comes after 27 seconds and then every second, until a member of the run is in the game, is
  not being teleported and is not in offline mode. Then it ends: a player who is inside is led back, and one who is outside is not, as today. Leon still
  ends it for who leaves.

> 🤖 Machine decision, 2026-12-26: the last film waits, instead of a gatekeeper who shows no film in this second. The cause is the other film, and one
> that has begun before the last device is lit would swallow it too. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: who comes back is led back by the same clock, instead of 27 seconds after the return. The film does not go on after a new
> login. Not validated by a human.

**Test.** `SSQDisciplesNecropolisPastTest`, red before:

- a logout 10 seconds after the film has begun and a return before its end: led back at 27 seconds; a return at 60 seconds: within a second, once;
- a talk with the gatekeeper after the last device is lit: the first film, no other while it runs, and the last one within a second after its end. 27
  seconds later the way back.

The cases for who is outside at 27 seconds and for who has left through Leon stay.

**Cost.** One timer a second for a run whose player is away, until the run closes, as for the film.

## 5. Baylor

### 5.1 Invincible twice at most (#967, #968)

**Wrong.**

- `BaylorsLair` counts his invincibilities in `castFinished`. He casts the skill (5225) on himself, and `Npc.tellScriptsOfTheSkill` tells the scripts only of
  a cast whose target is a player or a summon. The count stays at 0. Below 15 % of his health he orders the skill again each time it has ended.
- Each invincibility starts a timer of 30 seconds that ends the effect. When claws have ended one before its time, its timer still runs and cuts the next
  one short.

**Who hears of a finished cast.** 22 scripts do. If they were told of a cast on oneself too, these would begin to do something new:

| Script | Its skill on itself | What it would begin |
|---|---|---|
| `PrimevalIsle`, the Tyrannosaurus | Berserk (5087) | goes on to its next state and turns to whom it hates most |
| `Baium` | Baium Heal (4135) | another choice of a skill a second later, and the question whether he has left his lair |
| `Valakas` | Lava Skin (4680), Regeneration (4691) | the same |
| `Venom` | Instant Move (4222) | a teleport to the place it remembers |
| `EmeraldHorn` | Reflect Attack (6823) | one time of five it begins to reflect anew |
| `SavingSanta`, the turkey | Turkey's Choice (6100) | the judgement of its game |
| `Chamber`, the box | Large Firework (5758) | its death |
| `BaylorsLair` | Invincible (5225) | the count |

`EtisVanEtinaPhantom` (6735) and `SelMahumSquad` (6331, 6332) cast on themselves too, but ask for another skill. `SummonPc`, `DragonValley`,
`TarBeetle`, `Maguen`, `TullyWorkshop`, `Antharas`, `Beleth`, `LastImperialTomb`, `BlackdaggerWing`, `PrisonGuards`, `IceQueensCastle` and
`IceQueensCastleBattle` cast nothing on themselves that they wait for.

**Repair.** The event stays as it is. Baylor counts for himself:

- `Casting.cast(npc, skill)`, the form without a target, answers whether the cast has begun. It asks `Casts.start`, as `Creature.doCast` does, and no NPC
  overrides that. A cast does not begin while the NPC walks or the skill is not ready. None of the 27 callers reads the answer, and nothing changes for them.
- `becomeInvincible` counts only a cast that has begun, and only then plans its end. The timer ends the invincibility only when no later one has been
  counted. The second one below 15 % still gets no timer: it lasts as long as the effect.
- `countInvincibility` and its hook go.
- The comment of `NpcHooks.castFinished` says that a cast on itself is not told.

> 🤖 Machine decision, 2026-12-26: a repair in the script, instead of an event for casts on oneself. Seven other fights would change, and each of them needs a
> look of its own. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the cast is counted when it begins, instead of when it ends. Damage breaks only magic, which this skill is not. Not
> validated by a human.

**Test.** `BaylorsLairTest`:

- below 15 %, with each effect over before the next move: two casts, and then Berserk. Red before;
- a cast that does not begin is not counted, and ends nothing 30 seconds later;
- the first one is ended by claws, the second begins above 15 %, 20 seconds after the first: it ends 30 seconds after its own beginning. Red before.

The cases that told the script of a finished cast do two moves instead.

New `CastingTest`: a cast of an NPC that walks answers `false`, one of an NPC that stands `true`.

**Noticed.** From the third time on he uses Berserk and his punch. The second invincibility below 15 % is no longer ended by a timer.

### 5.2 A late beginning (#968)

**Wrong.** A run lasts 90 minutes, and `begin` sets what is left of them. A boss slain in the last five minutes gives the party five more, so the guide can
be asked after minute 90. What is left is then below zero, and the run closes about ten seconds later, in the middle of the scene. Shortly before minute 90
it closes in the scene too.

**Repair.** What is left is at least `TIME_TO_LEAVE`, the five minutes that every slain boss of the caverns gives.

> 🤖 Machine decision, 2026-12-26: at least five minutes, instead of a refusal. The guide has no line for one, and the scene of a minute always ends. Not
> validated by a human.

**Test.** `BaylorsLairTest`: a beginning at minute 84 leaves 6 minutes, at minutes 89 and 93 five. The last two red before.

## Open questions

None.
