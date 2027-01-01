# 017 — Rules of the game without a capability of their own

What was decided about the game and what no capability in [`openspec/specs/game`](../../openspec/specs/game) holds yet. A line leaves
this page when its capability is written. Where the original is known, it is followed; each line says what it rests on.

All rules here were decided while the code was rewritten, those of the owner are named.

> 🤖 Machine decision, 2026-12-25: the rules below without the word "owner" hold as written. Not validated by a human.

## Skills and combat

- **A skill with a limit of targets** takes the selected target first and then the nearest to its centre (`Reach`,
  [#408](https://github.com/l2nx/nx-l2/issues/408)). A limit of `a-b` in the data is `a` plus a random number below `b`, so 15-25 gives
  15 to 39; how the original reads it is not known. Skills without a limit in the data, as the wide ones of Antharas and Valakas, reach
  everybody. Before, the skills hit everybody in the circle.
- **Chain Heal** takes the most wounded first, and of equally wounded ones the nearest.
- **A target that moves away** is reached from 100 units farther. At one that stands only the range of the attack counts, unless the
  attacker cannot come nearer.
- **The shield of an armour set** gives its bonus only with the full set, as the client says.
- **With `.expoff`** a player refuses the experience it earns, not what a resurrection gives back.
- **How far monsters attack on sight** (450, while the data often say 1,000), and that they follow without a limit, stays as it came until
  there is a record of the official server.

## Epic bosses and raids

- **Points for a raid boss** are the number of its data (owner), whole for each member of the party. A boss without a number gives none:
  45 of 370, among them those of the Altars of Sacrifice and the first forms of Frintezza and Freya. A formula gave them 5 to 47 before.
- **Guards of a boss** stand in its data once, not in its script as well: Core has 17, each back after 6 minutes, Orfen 4
  ([#726](https://github.com/l2nx/nx-l2/issues/726)). Minions come back when the data of their leader say so (owner).
- **A place in the lair of an epic boss** is given up by a logout or by going back to the characters. Who loses the connection may come
  back within the time of that lair, and so may who was inside when the server went down.
- **At most 200 players** are in the lair of Valakas at a time; who leaves or dies makes room.
- **The raid on Beleth** is sent home 15 minutes after its last blow, not after the begin of the fight.

## Dungeons

- **Last Imperial Tomb and the Seed of Destruction** open again on Wednesday and Saturday at 6:30, the halls of the Seed of Infinity and the
  Kamalokas every day at 6:30, by the data and one guide.
- **One Kamaloka of each kind a day:** one hall, one Labyrinth of the Abyss and one Rim Kamaloka, whatever their level. A hall and a labyrinth take
  the day with the death that weakens or ends them for good (the boss of a hall, the small boss of a labyrinth), a Rim Kamaloka ten minutes after the
  entry; until then the players may leave and come back.
- **The Seed of Infinity** goes through its stages by the kills of the players and begins anew every Monday at noon; the numbers are settings
  (`l2nx.gracia`). They rest on one guide. The defence of the Heart of Infinity counts a Soul Devourer that has reached the end of the hall,
  since the geodata have no way on to Ekimus.
- **Through the crack in a dead tumour** go with the leader all members of the party who are near; the tears of the leader pay for all.
- **In the Den of Evil** an Eye of Kasha comes back after 15 seconds, four of a kind explode after 2 minutes, and the monsters of the room die
  with them. The times come from the old script, no source confirms them.

## Clans, residences and sieges

- **An order of knights** is reinforced from 10 to 25 members for 5,000 reputation, each order once and for ever (owner). It does not grow with
  the level of the clan.
- **A clan owns one clan hall,** bought or won. Who has one neither bids nor registers for another, and a bidder that has got one meanwhile
  loses, so the next bid wins.
- **The owner of a clan hall that is fought for** loses it when the siege ends without a winner. The exception after a restart is in
  [006](006-database.md).
- **The clan that owns a fortress** opens its doors by a click, only those made for it and not while its siege runs.
- **A guard of a castle, a fort or a hall** follows an enemy it does not see any more up to 1,800 units from its own place and forgets it beyond,
  or it would never go home.
- **Who enters the game on the ground of a running siege** is sent to a town unless it defends there; in a residence with an owner only that clan
  and its defenders may enter. Nobody can tell a guest from who was left behind.
- **The castle gets exactly the part of the tax it has set;** the tax of the area goes to nobody. The price of the player does not change.

## Items, pets and characters

- **Loot a bag has no room for** falls at the feet of its player and is protected for it, also with auto loot; adena above the limit too.
  `GroundItems` is the only way of an item onto the ground and off it: all is asked before the item leaves the ground, and what is more than an
  item, a cursed weapon or a flag, adds its `PickUpRule`.
- **The body of a dead pet** lies for 24 hours of real time, also while its owner or the server is away. What it carries stays with the owner and
  cannot be traded or mailed while the pet is dead. The client says that the items are lost: a departure on purpose.
- **A quest item that is lost** locks no quest: the NPC who gave it gives it again, and trophies can be hunted again.
- **Learning skills:** `SkillLearning` is the one door and `LearnPrice` the one place that knows a price; the list, the details and the learning
  ask trainer, offer, right and price anew. Skills of a certified subclass are taught only to the base class and after More Than Meets the Eye.
- **On the Isle of Souls** a master of another race only tells about the changes of class and offers none.
- **A character marked for deletion** cannot enter the game; the client offers to restore it first.
- **The next summon of a clan airship** after a restart is free, since the licence keeps that it is paid. Rejected: the airship waits in a dock,
  which holds only one.
- **Experience in a party** is shared by the table of level gaps of High Five instead of the older rule by level, for the description of the
  setting; there is no better source.
