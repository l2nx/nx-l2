# Specs index

Feature specs live in `docs/specs/NNN-<feature>.md`. A new spec gets its line here in the same pass.
Deferred work: a GitHub issue holds the details, [TODO.md](TODO.md) is the generated list of open issues.
Finished one-time specs are kept in [archive/](archive/).
What was decided without the owner carries a line `> 🤖 Machine decision, <date>: … Not validated by a human.`; the line goes when a person has confirmed it.

| #   | Feature             | File                                                           |
| --- | ------------------- | -------------------------------------------------------------- |
| 001 | project design      | [001-project-design.md](specs/001-project-design.md)           |
| 002 | Spring Boot runtime | [002-spring-boot-runtime.md](specs/002-spring-boot-runtime.md) |
| 003 | engine core         | [003-engine-core/spec.md](specs/003-engine-core/spec.md)       |
| 005 | code formatting     | [005-code-formatting.md](specs/005-code-formatting.md)         |
| 006 | database            | [006-database.md](specs/006-database.md)                       |
| 007 | java conventions    | [007-java-conventions.md](specs/007-java-conventions.md)       |
| 008 | network             | [008-network.md](specs/008-network.md)                         |
| 009 | load harness        | [009-load-harness.md](specs/009-load-harness.md)               |
| 010 | mail                | [010-mail/spec.md](specs/010-mail/spec.md)                     |
| 011 | chat                | [011-chat.md](specs/011-chat.md)                               |
| 012 | client input        | [012-client-input.md](specs/012-client-input.md)               |
| 013 | L2NX adapter host   | [013-l2nx-adapter.md](specs/013-l2nx-adapter.md)               |
| 014 | dialog actions      | [014-dialog-actions.md](specs/014-dialog-actions.md)           |
| 015 | script API          | [015-script-api.md](specs/015-script-api.md)                   |
| 016 | community board     | [016-community-board.md](specs/016-community-board.md)         |
| 017 | rules of the game   | [017-game-rules.md](specs/017-game-rules.md)                   |

## OpenSpec capabilities

New behaviour is specified in [OpenSpec](https://github.com/Fission-AI/OpenSpec): what holds now in `openspec/specs/<capability>/spec.md`, work in progress in `openspec/changes/`.
The numbered specs above move there when a task touches their feature.
The name of a capability is its path. The folder it lies in is its parent, named in the last line of its Purpose.

| Capability | What it covers | State |
| --- | --- | --- |
| `game/character/henna` | Hennas of a character: having one drawn or erased, how many a class can have, what becomes of them when the class changes. | [living](../openspec/specs/game/character/henna/spec.md) |
| `game/character/skill-enchant` | Enchanting a skill along its routes: who can do it, the four kinds, what each costs and how it ends. | [living](../openspec/specs/game/character/skill-enchant/spec.md) |
| `game/character/subclass` | How a character gets a subclass, plays another of its classes and gives one up for another, and what each class keeps for itself. Class transfers and certificates are not part of it. | [living](../openspec/specs/game/character/subclass/spec.md) |
| `game/character/walk` | Where a click on the ground leads a player when something stands in between, and when the walk begins. How monsters and summons find their way stays in [001](specs/001-project-design.md) §7. | [change nx-l2-821](../openspec/changes/nx-l2-821-path-search/proposal.md) |
| `game/chat/block-list` | Whom a player does not want to hear, and the refusal of everybody at once: who can be blocked and what it keeps away. | [living](../openspec/specs/game/chat/block-list/spec.md) |
| `game/chat/friend` | Two players who are friends: how it begins and ends, what each sees of the other, private messages. The invitation is `game/player-request/player-request`; the address book of the mail is not part of it. | [living](../openspec/specs/game/chat/friend/spec.md) |
| `game/chronicle/summon-order` | What a player orders its servitor and its pet to do, and when an order is refused. How a summon walks, fights and casts is not part of it. | [living](../openspec/specs/game/chronicle/summon-order/spec.md) |
| `game/clan/alliance` | Alliances of clans: how one is founded and dissolved, how a clan comes in and leaves, and what members see of it. Its crest belongs to the crests. | [living](../openspec/specs/game/clan/alliance/spec.md) |
| `game/clan/crest` | The name of a clan and the crests of it and its alliance: what picture a crest is, who sets it, how often, and who sees it. | [change](../openspec/changes/nx-l2-348-clan-crests/proposal.md) |
| `game/clan/member` | Who is in a clan: joining, leaving, being expelled, and what the members see of their clan. Rights of a rank, wars, alliances and the growth of a clan are not part of it. | [living](../openspec/specs/game/clan/member/spec.md) |
| `game/clan/rank` | The ranks of a clan: the rights of each, who gives a member a rank, what members see of it. What a right allows belongs where it is used. | [change](../openspec/changes/nx-l2-348-clan-ranks/proposal.md) |
| `game/clan/skill` | Which skills of a clan and its subunits a member has, and when they get and lose them. Learning one belongs to the skill trees, the skills of a residence to residences. | [living](../openspec/specs/game/clan/skill/spec.md) |
| `game/clan/subunit` | Which subunit a member is in, how subunits are named, and who looks after a member of the academy. The skills of a subunit are not part of it. | [change](../openspec/changes/nx-l2-348-clan-ranks/proposal.md) |
| `game/clan/war` | Wars between two clans: how one begins and ends, and what members see of it. What it changes in a fight and for the reputation belongs there. | [living](../openspec/specs/game/clan/war/spec.md) |
| `game/client-view/crowd` | What a client is not told about a player that very many clients see at once. Which objects a client knows and how often a changed state is sent stays in 003, [replication](specs/003-engine-core/replication.md). | [change nx-l2-456](../openspec/changes/nx-l2-456-client-view-crowd/proposal.md), built; the runs with a crowd are open |
| `game/client-view/map` | What the map of the client and its compass show a player: who owns what, where the cursed weapons are, what kind of place this is. | [change](../openspec/changes/nx-l2-348-map/proposal.md) |
| `game/client-view/quest-log` | What the client knows of the quests of its player: the list with the steps, the mark, the kills, and giving a quest up. What a quest asks for and gives is not part of it. | [change](../openspec/changes/nx-l2-384-quest-log/proposal.md) |
| `game/combat/attack` | Hitting with a weapon: when a blow is decided and lands, when a shot is spent, attack stance. Skills are `game/combat/cast`; who in a crowd sees a hit is `game/client-view/crowd`. | [change nx-l2-439](../openspec/changes/nx-l2-439-combat/proposal.md), approved, not built |
| `game/combat/cast` | Using a skill: start, launch, end and interruption of a main and a side cast, cooldowns. Whom a skill hits and what it does are not part of it. | [living](../openspec/specs/game/combat/cast/spec.md); in work: [change](../openspec/changes/nx-l2-439-combat/proposal.md) |
| `game/combat/death` | What a death ends, where a dead character may get up, resurrection. The window that asks for the consent is `game/player-request/player-question`. | [change nx-l2-439](../openspec/changes/nx-l2-439-combat/proposal.md), approved, not built |
| `game/combat/symbol` | A symbol that a skill has put on the ground: whom it reaches, how long its effect stays, who answers for it. The cast that puts it there is `game/combat/cast`. | [change nx-l2-808](../openspec/changes/nx-l2-808-symbols/proposal.md) |
| `game/item/attribute` | Attributes on weapons and armor: putting them on with stones, having an NPC take them off. What they do in a fight is not part of it. | [living](../openspec/specs/game/item/attribute/spec.md) |
| `game/item/augmentation` | Putting options on a weapon or a piece of jewelry with a life stone and taking them off: what fits, what it costs, who serves it. What an option does is not part of it. | [living](../openspec/specs/game/item/augmentation/spec.md) |
| `game/item/enchant` | Raising the enchant level of an item with a scroll: how an enchant ends and what it costs. Attributes are `game/item/attribute`, skills are `game/character/skill-enchant`. | [living](../openspec/specs/game/item/enchant/spec.md) |
| `game/item/exchange` | The hand-to-hand deal of two characters: who may begin it, what ends it, when it counts. Selling through an open store is not part of it. | [change nx-l2-348](../openspec/changes/nx-l2-348-exchange-and-warehouse/proposal.md), approved, not built yet |
| `game/item/ground` | Items that lie in the world: how long, what survives a restart, how many a character may leave behind. What a monster drops and who may take it first is not part of it. | [change](../openspec/changes/nx-l2-786-dropped-items/proposal.md) |
| `game/item/multisell` | Exchanging items and points for others by a list an NPC, the community board or a game master opens. Buying for adena from an NPC is `game/item/npc-shop`. | [change](../openspec/changes/nx-l2-348-multisell/proposal.md) |
| `game/item/npc-shop` | Buying from an NPC, selling to it and taking back what was sold: what a player sees, when a deal counts, what it costs. | [change](../openspec/changes/nx-l2-348-npc-shop/proposal.md) |
| `game/item/pet-inventory` | The items a pet carries: what its owner sees, how they move between the two, what the pet uses or picks up on order. Other orders are `game/chronicle/summon-order`. | [change](../openspec/changes/nx-l2-575-pet-bag/proposal.md) |
| `game/item/private-store` | Selling and buying through the store a character opens: when a deal counts, what a list holds. Workshops and the sale of buffs are not part of it. | [change nx-l2-348](../openspec/changes/nx-l2-348-private-store/proposal.md), approved, not built yet |
| `game/item/warehouse` | Depositing and withdrawing items: own and clan warehouse, freight of a character, and sending items into the freight of another one. How containers are stored is not part of it. | [living](../openspec/specs/game/item/warehouse/spec.md); in work: [change](../openspec/changes/nx-l2-348-exchange-and-warehouse/proposal.md) |
| `game/party/channel-matching-room` | Rooms in which the leader of a command channel looks for more parties: who opens, enters and changes one, who is in it without asking, what ends it. | [change](../openspec/changes/nx-l2-595-channel-matching-room/proposal.md) |
| `game/party/command-channel` | Several parties under one leader: who may form a channel, how a party comes in and goes, what ends it, what its members see. Its loot and experience, and matching rooms, are not part of it. | [change nx-l2-597](../openspec/changes/nx-l2-597-command-channel/proposal.md) |
| `game/party/matching-room` | Rooms in which players look for a party: who opens, enters and changes one, what ends it, and who is listed as looking for a party. The party itself is `game/party/party`; rooms for command channels are not part of it. | [change](../openspec/changes/nx-l2-348-party-matching/proposal.md) |
| `game/party/party` | A party of players: how it begins, who may join and leave, who leads it. Sharing loot and experience, matching rooms and the command channel are not part of it. | [living](../openspec/specs/game/party/party/spec.md) |
| `game/player-request/player-question` | The yes-or-no window by which the server asks a player: which answer counts, for how long, for whom. What one player asks of another is `game/player-request/player-request`. | [change nx-l2-439](../openspec/changes/nx-l2-439-combat/proposal.md), approved, not built |
| `game/player-request/player-request` | What one player asks another for: who may ask, how long it stands, what ends it. What follows from the answer belongs to the capability it serves. | [living](../openspec/specs/game/player-request/player-request/spec.md) |
| `game/world/door` | What can be done to a door, a castle gate among them: blows, skills, repair. Who may attack one and when it opens are not part of it. | [living](../openspec/specs/game/world/door/spec.md) |
| `game/world/vehicle` | Ferries and airships: how they keep their timetable, who is on board, how passengers come ashore, the fuel of a clan airship. | [living](../openspec/specs/game/world/vehicle/spec.md) |
| `server/configuration` | Where the settings of a server come from, which source wins, what a wrong one does and what a reload reaches. A single setting belongs to the capability it changes. | [change](../openspec/changes/nx-l2-17-settings-of-the-host/proposal.md) |
