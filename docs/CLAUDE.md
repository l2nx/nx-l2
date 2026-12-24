# Specs index

Feature specs live in `docs/specs/NNN-<feature>.md`. Any spec change updates this table in the same pass.
Deferred work: a GitHub issue holds the details, [TODO.md](TODO.md) is the generated list of open issues.
Finished one-time specs are kept in [archive/](archive/).

| #   | Feature             | Date       | File                                                           |
| --- | ------------------- | ---------- | -------------------------------------------------------------- |
| 001 | project design      | 2026-10-17 | [001-project-design.md](specs/001-project-design.md)           |
| 002 | Spring Boot runtime | 2026-10-31 | [002-spring-boot-runtime.md](specs/002-spring-boot-runtime.md) |
| 003 | engine core         | 2026-10-20 | [003-engine-core/spec.md](specs/003-engine-core/spec.md)       |
| 005 | code formatting     | 2026-10-19 | [005-code-formatting.md](specs/005-code-formatting.md)         |
| 006 | database            | 2026-10-31 | [006-database.md](specs/006-database.md)                       |
| 007 | java conventions    | 2026-10-19 | [007-java-conventions.md](specs/007-java-conventions.md)       |
| 008 | network             | 2026-10-31 | [008-network.md](specs/008-network.md)                         |
| 009 | load harness        | 2026-11-16 | [009-load-harness.md](specs/009-load-harness.md)               |
| 010 | mail                | 2026-11-01 | [010-mail/spec.md](specs/010-mail/spec.md)                     |
| 011 | chat                | 2026-12-21 | [011-chat.md](specs/011-chat.md)                               |
| 012 | client input        | 2026-12-21 | [012-client-input.md](specs/012-client-input.md)               |
| 013 | L2NX adapter host   | 2026-12-21 | [013-l2nx-adapter.md](specs/013-l2nx-adapter.md)               |
| 014 | dialog actions      | 2026-12-22 | [014-dialog-actions.md](specs/014-dialog-actions.md)           |
| 015 | script API          | 2026-12-22 | [015-script-api.md](specs/015-script-api.md)                   |
| 016 | community board     | 2026-12-22 | [016-community-board.md](specs/016-community-board.md)         |

## OpenSpec capabilities

New behaviour is specified in [OpenSpec](https://github.com/Fission-AI/OpenSpec): what holds now in `openspec/specs/<capability>/spec.md`, work in progress in `openspec/changes/`.
The numbered specs above move there when a task touches their feature.
The name of a capability is its path. The folder it lies in is its parent, named in the last line of its Purpose.

| Capability          | What it covers                                                                                                                                                                                                     | State                                                                                                         |
| ------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------- |
| `game/client-view/crowd` | What a client is not told about a player that very many clients see at once. Which objects a client knows and how often a changed state is sent stays in 003, [replication](specs/003-engine-core/replication.md). | [change nx-l2-456](../openspec/changes/nx-l2-456-client-view-crowd/proposal.md), built; the runs with a crowd are open |
| `exchange`          | The hand-to-hand deal of two characters: who may begin it, what ends it, when it counts. Selling through an open store is not part of it.                                                                          | [change nx-l2-348](../openspec/changes/nx-l2-348-exchange-and-warehouse/proposal.md), approved, not built yet |
| `warehouse`         | Depositing and withdrawing items: own and clan warehouse, freight of a character. How containers are stored, and sending a package, are not part of it.                                                            | the same change                                                                                               |
| `game/item/private-store`     | Selling and buying through the store a character opens: when a deal counts, what a list holds. Workshops and the sale of buffs are not part of it.                                                                 | [change nx-l2-348](../openspec/changes/nx-l2-348-private-store/proposal.md), approved, not built yet          |
| `game/player-request/player-request`    | What one player asks another for: who may ask, how long it stands, what ends it. What follows from the answer belongs to the capability it serves.                                                                 | [change nx-l2-party](../openspec/changes/nx-l2-party/proposal.md), in work                                    |
| `party`             | A party of players: how it begins, who may join and leave, who leads it. Sharing loot and experience, matching rooms and the command channel are not part of it.                                                   | the same change                                                                                               |
| `game/combat/attack` | Hitting with a weapon: when a blow is decided and lands, when a shot is spent, attack stance. Skills are `game/combat/cast`; who in a crowd sees a hit is `game/client-view/crowd`. | [change nx-l2-439](../openspec/changes/nx-l2-439-combat/proposal.md), approved, not built |
| `game/combat/death` | What a death ends, where a dead character may get up, resurrection. The window that asks for the consent is `game/player-request/player-question`. | the same change |
| `game/combat/cast` | Using a skill: start, launch, end and interruption of a main and a side cast, cooldowns. Whom a skill hits and what it does are not part of it. | the same change |
| `game/player-request/player-question` | The yes-or-no window by which the server asks a player: which answer counts, for how long, for whom. What one player asks of another is `game/player-request/player-request`. | the same change |
| `friend` | Two players who are friends: how it begins and ends, what each sees of the other, private messages. The invitation is `game/player-request/player-request`; the address book of the mail is not part of it. | [change nx-l2-friends](../openspec/changes/nx-l2-friends/proposal.md) |
| `game/chat/block-list` | Whom a player does not want to hear, and the refusal of everybody at once: who can be blocked and what it keeps away. | the same change |
| `game/clan/alliance` | Alliances of clans: how one is founded and dissolved, how a clan comes in and leaves, and what members see of it. Its crest belongs to the crests. | [change](../openspec/changes/nx-l2-348-clan-alliance/proposal.md) |
| `game/clan/crest` | The name of a clan and the crests of it and its alliance: what picture a crest is, who sets it, how often, and who sees it. | [change](../openspec/changes/nx-l2-348-clan-crests/proposal.md) |
| `game/clan/member` | Who is in a clan: joining, leaving, being expelled, and what the members see of their clan. Rights of a rank, wars, alliances and the growth of a clan are not part of it. | [change](../openspec/changes/nx-l2-348-clan-membership/proposal.md) |
| `game/clan/rank` | The ranks of a clan: the rights of each, who gives a member a rank, what members see of it. What a right allows belongs where it is used. | [change](../openspec/changes/nx-l2-348-clan-ranks/proposal.md) |
| `game/clan/skill` | Which skills of a clan and its subunits a member has, and when they get and lose them. Learning one belongs to the skill trees, the skills of a residence to residences. | [living](../openspec/specs/game/clan/skill/spec.md) |
| `game/clan/subunit` | Which subunit a member is in, how subunits are named, and who looks after a member of the academy. The skills of a subunit are not part of it. | [change](../openspec/changes/nx-l2-348-clan-ranks/proposal.md) |
| `game/clan/war` | Wars between two clans: how one begins and ends, and what members see of it. What it changes in a fight and for the reputation belongs there. | [change](../openspec/changes/nx-l2-348-clan-war/proposal.md) |
| `subclass` | How a character gets a subclass, plays another of its classes and gives one up for another, and what each class keeps for itself. Class transfers and certificates are not part of it. | [change](../openspec/changes/nx-l2-348-subclass/proposal.md) |
| `game/party/matching-room` | Rooms in which players look for a party: who opens, enters and changes one, what ends it, and who is listed as looking for a party. The party itself is `party`; rooms for command channels are not part of it. | [change](../openspec/changes/nx-l2-348-party-matching/proposal.md) |
| `game/party/command-channel` | Several parties under one leader: who may form a channel, how a party comes in and goes, what ends it, what its members see. Its loot and experience, and matching rooms, are not part of it. | [change nx-l2-597](../openspec/changes/nx-l2-597-command-channel/proposal.md) |
| `channel-matching-room` | Rooms in which the leader of a command channel looks for more parties: who opens, enters and changes one, who is in it without asking, what ends it. | [change](../openspec/changes/nx-l2-595-channel-matching-room/proposal.md) |
