# Territory wards, lord quests and spawn commands are repaired

## Why

Four old defects, found while the code around them was rewritten and filed instead of fixed in passing. All were read in the code, none was
played:

- a ward brought home for a territory without a clan stops half way: the old territory keeps the skills of a ward it no longer has, and
  nobody hears of the capture (l2nx/nx-l2#889);
- a ward in hand when the server goes down stays with its carrier as an item that cannot be taken off, dropped, destroyed or sold, and
  slows them for ever (l2nx/nx-l2#888);
- a spawn command of a game master takes any count and can hold the world, and six smaller defects of the same commands (l2nx/nx-l2#897);
- a member of the clan who has begun the same quest to become a lord cannot help the lord of the castle (l2nx/nx-l2#892).

## What Changes

- Territory war: a ward comes home as a whole, also for a territory without a clan. The message then names the territory instead of a clan.
  In addition the channel of a war that ended while the server was down closes 10 minutes after the start of the server, as after any other war.
- World entry: a character loses the territory wards it still has from before the stop of the server.
- Spawn commands: a count over 50 is refused; `//spawn_misc` fills its room in portions; a wrong number, a name after two spaces and a page
  past the end are answered as they should be; an NPC that does not come leaves no empty spawn behind and is not reported as created.
- Lord quests of Gludio, Dion, Innadril, Oren and Rune: the NPC of an errand answers the helper of the lord, whatever quest the helper has.
  The other quests with helpers stay as they are in this change;
  the clan oaths 118 and 123 follow in `nx-l2-870-quest-repairs`.

> 🤖 Machine decision, 2026-12-25: no delta spec, instead of one for each repair. The repairs add no rule of the game: they make the code do
> what it already sets out to do. Not validated by a human.

## Impact

- **Code:** `chronicles/high-five/server` (`TerritoryWarManager`, `PlayerWorldEntry`, `QuestTalks`, `QuestRegistration`) and
  `chronicles/high-five/scripts` (`AdminSpawn`, `CastleLords`, `Confidants`), with their tests.
- **Players:** all but the spawn commands can be noticed; that is their purpose.
- **Game masters:** a count over 50 is refused, also for `//summon` of an NPC, which spawns through the same command.
- **Data, API, database, other repositories:** none.

## Out of scope

- Who owns the wards of a territory without a clan after the war: stays as it is.
- The save at the stop of the server: it still stores the ward in hand, and the next entry takes it away.
- The scene of l2nx/nx-l2#888 on a real server, a crash with a ward in hand: the light test proves the step of the entry alone, so the
  issue stays open until the scene is played.
- The other quests with helpers: the order of 334, 454, 501 and 503 stays. The clan oaths 118 and 123 get the new order in
  `nx-l2-870-quest-repairs`.
- New answers for commands that work: only the wrong ones change.
