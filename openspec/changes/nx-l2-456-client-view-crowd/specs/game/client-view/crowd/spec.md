## Purpose

What a client is not told about a player that very many clients see at once. Everybody in a siege or around an epic boss sees everybody, and telling everybody everything
would cost more than the network and the server have. The nearest viewers see a player whole. The others see where the player is, where it goes and whether it lives, but not every
swing of a fight that does not concern them.

Which objects a client knows, and how often a changed state is sent, is not decided here but in `docs/specs/003-engine-core/replication.md`.

- **Shown player:** the player an event is about.
- **Viewer:** a client that has the shown player in its view.
- **Near viewer:** one of the viewers nearest to the shown player, as many as `near-viewers` says. Every other viewer is a **far viewer**.
- **To see a player whole:** to get every event about it, as without a crowd.

**Where a rule is.** Each rule is a requirement of its own, so a change touches one of them:

| Question                                                                | Requirement                                                |
| ----------------------------------------------------------------------- | ---------------------------------------------------------- |
| How many viewers see a player whole, and from when on is it a crowd?    | The nearest viewers see a player whole                     |
| How soon does a viewer that walks up see everything?                    | The near viewers are chosen again                          |
| Hits, casts, turns, target selections                                   | A far viewer is not shown the fight of strangers           |
| Equipment, title, visual effects, speed                                 | A far viewer learns a new appearance later                 |
| Transformation, mount                                                   | A new shape is shown to everybody at once                  |
| How soon does a client know everybody around it?                        | A crowd that is new to a client is shown in turns, and the three after it |
| Movement, death, combat stance, disappearing                            | A far viewer knows where a player is and whether it fights |
| PvP flag, karma                                                         | A far viewer learns a changed flag a little later          |
| The end of a turn, the cancel of a cast                                 | The end of a turn or a cast is shown to everybody          |
| Emotes, level up, shop signs, picking up an item                        | Rare gestures and signs are shown to everybody             |
| An event nobody has thought of                                          | An event without a rule is shown                           |
| Who sees everything although far away                                   | the five requirements that begin with "Whole at any distance" |
| Command channel, clan, alliance                                         | Large groups see each other like strangers                 |
| Epic bosses, monsters, summons                                          | An NPC is shown whole; A summon is shown like its owner    |

Parent: `game/client-view`

## ADDED Requirements

### Requirement: The nearest viewers see a player whole

The server SHALL send every event about a shown player to its near viewers: the 400 nearest ones, by default (setting `l2nx.replication.crowd.near-viewers`). With that many viewers
or fewer all of them are near, and this spec changes nothing. Distances are compared in steps of 128 units: among viewers equally far by that measure any may be
the near one, but not the same few for every shown player. A setting above the number of players online switches the crowd rules off.

#### Scenario: Not a crowd

- **WHEN** 400 clients see a player who fights
- **THEN** each of them gets every hit, cast, turn and change of appearance, the same bytes as without crowd rules

#### Scenario: A crowd

- **WHEN** 2,500 clients see a player who hits a monster
- **THEN** the 400 nearest of them get the hit

#### Scenario: Everybody in one spot

- **WHEN** 2,500 players stand within the same 128 units, at the feet of an epic boss
- **THEN** each player is shown whole to 400 of the others
- **AND** each client sees about 400 players whole, none of them all and none of them nobody

### Requirement: The near viewers are chosen again

The server SHALL choose the near viewers of a player again every 2 seconds, by default (setting `l2nx.replication.crowd.near-refresh`), by where everybody stood at most half a second before. Under load a choice may come later.

#### Scenario: A viewer walks up

- **WHEN** a far viewer walks to a place among the 400 nearest
- **THEN** it sees the player whole within 3 seconds
- **AND** it gets none of the hits and casts it has missed

### Requirement: A far viewer is not shown the fight of strangers

The server SHALL NOT send a far viewer the hits of the shown player, the start and launch of its casts, its turning on the spot, and its selecting or leaving a target. Nor
SHALL it send a far viewer the picture of a skill that nobody casts: soulshots and spiritshots, potions, the skills of a cubic, the taking of souls. A picture that an NPC shows is
seen by all its viewers, as everything about an NPC.

#### Scenario: Strangers fight far away

- **WHEN** a player far from the viewer turns to another player, hits it and casts at it
- **THEN** the viewer gets neither the turn, nor the hit, nor the cast

#### Scenario: A stranger drinks a potion

- **WHEN** a player far from the viewer drinks a potion
- **THEN** the viewer is not shown it

### Requirement: A far viewer learns a new appearance later

The server SHALL send a far viewer a changed appearance (equipment, colours, title, visual effects, and the speed of running, attacking and casting) only when it becomes a near viewer or
begins to see the player whole for another reason, and then at once. If the appearance is the one the viewer already has, nothing SHALL be sent.

#### Scenario: New armour, seen later

- **WHEN** a far player changes its armour, and 40 seconds later the viewer becomes a near one
- **THEN** the viewer sees the old armour until then, and the new one at that moment

#### Scenario: Nothing has changed

- **WHEN** a viewer becomes a near one and already has the current appearance
- **THEN** no appearance is sent

### Requirement: A new shape is shown to everybody at once

The server SHALL send a transformation and its end, and mounting and dismounting, to every viewer at once, or the player would look like somebody else.

#### Scenario: A far player transforms

- **WHEN** a far player transforms
- **THEN** the viewer sees the new shape at once

### Requirement: A crowd that is new to a client is shown in turns

The server SHALL show a client at most 100 characters that are new to it within 50 ms at once: whoever walks, teleports or logs in to a place, and whoever comes there while it stands. If there are more,
it SHALL show them nearest first in turns of 25 to 100, the fewer the more clients wait, until the client knows everybody it can see (owner, 2026-12-22). A character that has not had its turn is not in the view of that client.

#### Scenario: Before its turn

- **WHEN** a character that has not had its turn for a client puts on other armor
- **THEN** that client is told nothing, and sees the new armor when the turn comes

#### Scenario: An ordinary town

- **WHEN** a player arrives where 80 others stand
- **THEN** its client is shown all of them at once

#### Scenario: One player arrives in a crowd

- **WHEN** a player teleports into a crowd of 2,500
- **THEN** its client is shown the 100 nearest at once and everybody else within a few seconds, each of them once
- **AND** the client is not disconnected for what waits for it

#### Scenario: Everybody arrives at once

- **WHEN** a siege begins and 2,500 players are sent to one town
- **THEN** each client is shown the first players around it within about a second, the nearest 100 within 3.6 seconds and the nearest 400 within 14 seconds, before the others

#### Scenario: Attacked by somebody unseen

- **WHEN** a player whose turn has not come attacks the viewer
- **THEN** the client is shown the attacker before the hit

#### Scenario: Gone before its turn

- **WHEN** a player leaves the place before a client was shown it
- **THEN** that client never hears of it

### Requirement: Whom a client has to know does not wait for a turn

Out of turn, whoever stands nearer, a client SHALL be shown its own summon, the members of its party, and a player that attacks it or casts at it. Monsters, NPCs, doors and items do not wait.

What the server decides is not touched: whom an area reaches, whom a monster sees and whom a skill may select are asked of the world, never of a view.

#### Scenario: Attacked by somebody whose turn has not come

- **WHEN** a player in a crowd is attacked by one its client has not been shown yet
- **THEN** its client is shown the attacker before the blow

### Requirement: The turns stay within a rate of bytes

All turns together SHALL stay within a rate of bytes, 36 MB a second by default (setting `l2nx.replication.view.fill-rate`). A client that has not yet taken more than 512 KB of what it was sent (setting
`l2nx.replication.view.unsent-limit`) SHALL be passed over until it has.

#### Scenario: A slow client

- **WHEN** a client has more than 512 KB of what it was sent still to take
- **THEN** it is shown nobody new until it has taken it, and the others go on

### Requirement: The nearest are known within seconds

When everybody arrives at once, each client SHALL know the 100 nearest and the 400 nearest within these times, at the default rate:

| In one place | 100 nearest | 400 nearest |
| --- | --- | --- |
| 1,000 | 1.5 s | 6 s |
| 2,500 | 3.6 s | 14 s |

#### Scenario: A thousand at once

- **WHEN** 1,000 players arrive in one place at once
- **THEN** each client knows the 100 nearest within 1.5 s and the 400 nearest within 6 s

### Requirement: A crowd that is sent away vanishes first

When many are sent away at once, by the beginning or the end of a siege or out of a zone, the server SHALL first take them out of the view of everybody, those who stay included, and everybody out of theirs, and
then move each in its turn. The last of 1,250 SHALL wait no longer than three seconds. Whoever stays after all SHALL be shown the others who stay, and they to it, as somebody new to the client.

#### Scenario: A siege begins

- **WHEN** a siege begins with 1,000 players on the field who may not stay
- **THEN** they disappear for each other and for the defenders at once and arrive in town one after another

#### Scenario: Somebody may stay after all

- **WHEN** two of them have left the zone of the siege before their turn
- **THEN** both stay where they are, and they and the others who stay are shown each other again

### Requirement: Who waits to be sent away is out of reach

Until its turn each SHALL wait where nothing reaches it and it reaches nobody: no blow, no skill, no healing, no trade. It SHALL cast nothing meanwhile, and a cast that has begun SHALL break off. A target, an
attack and a walk after one of them SHALL end. Whoever leaves the game or dies before its turn SHALL be moved first. The place where they wait SHALL be no instance to any rule and SHALL never be saved.

#### Scenario: A blow on its way

- **WHEN** a defender has begun a blow at one of them, and the siege begins before it lands
- **THEN** the blow is lost

#### Scenario: It leaves the game before its turn

- **WHEN** a player who has to leave a castle closes the game while it waits
- **THEN** it is saved where it was sent, not in the castle

### Requirement: What a player asks for while it waits to be sent away is not lost

Whatever its player asks for meanwhile SHALL be done after it has gone. What falls from it SHALL lie where it came from, for the others to see.

#### Scenario: A walk ordered too early

- **WHEN** a player orders a walk while it waits to be sent away
- **THEN** it walks from the place it has been sent to

### Requirement: A far viewer knows where a player is and whether it fights

The server SHALL send a far viewer at once: disappearing, invisibility included; start, stop and correction of a movement, the change between walking and running, and a teleport; the movement of a rush, a jump
or a knock back; death, feigned death, resurrection, sitting down and getting up; begin and end of the combat stance; every relation that says who may be attacked. How soon a player appears to a client is the requirement "A crowd that is new to a client is shown in turns".

#### Scenario: A far fight ends

- **WHEN** a player far from the viewer walks to an enemy, fights and dies
- **THEN** the viewer sees it walk, stand in combat stance and fall

### Requirement: A far viewer learns a changed flag a little later

A changed PvP flag or karma SHALL reach the near viewers first. When the flags of many players change together, the far viewers MAY get them later, in seconds, not minutes (owner, 2026-12-22).

#### Scenario: Many flags at once

- **WHEN** the PvP flags of a whole crowd change together
- **THEN** the 400 nearest viewers of each player see it first, and the others within seconds

### Requirement: The end of a turn or a cast is shown to everybody

The server SHALL send every viewer the end of a turn and the cancel of a cast. A viewer may have seen it begin when it was near, or because the cast was aimed at it.

#### Scenario: Near at the start, far at the end

- **WHEN** a near viewer sees a player begin to turn, becomes a far one, and the player stops turning
- **THEN** the viewer sees it stop

### Requirement: Rare gestures and signs are shown to everybody

The server SHALL send every viewer the emotes of a player, its level up, the sign of its private store or workshop, its picking up of an item, and the message that it has enchanted
an item to a high level. They are too rare to matter for the load.

#### Scenario: A shop in a full town

- **WHEN** a player whom 600 clients see opens a private store
- **THEN** all 600 see its sign

### Requirement: An event without a rule is shown

The server SHALL send an event that this spec does not name to every viewer.

#### Scenario: A new kind of event

- **WHEN** the server learns to send a new kind of event, and nobody has given it a rule here
- **THEN** every viewer gets it

### Requirement: Whole at any distance: the selected target

The server SHALL show a player whole to a viewer that has selected it as its target, from the selection until the near viewers are chosen the next time after the viewer has selected something else.

#### Scenario: Selecting somebody far away

- **WHEN** a viewer selects a far player
- **THEN** it gets the current appearance at once, and every hit and cast of that player from then on

### Requirement: Whole at any distance: the party

The server SHALL show the members of a party whole to each other.

#### Scenario: A healer far behind

- **WHEN** a party member far from the healer hits a monster and changes its weapon
- **THEN** the healer gets the hit and the new appearance

### Requirement: Whole at any distance: the attacker

The server SHALL show a player whole to a viewer whom, or whose summon, this player or its summon has attacked, with a hit or a skill, for at least 15 seconds from the last attack, the time of the
combat stance. Attacks from before the player was in a crowd do not count. It ends when the near viewers are chosen the next time after that.

#### Scenario: An archer far away

- **WHEN** a far player shoots the viewer and then buffs itself
- **THEN** the viewer gets both the shot and the buff

### Requirement: Whole at any distance: what is aimed at the viewer

The server SHALL send a far viewer each hit and cast that is aimed at it, and each cast on an area it stands in, whoever it comes from. Whom an area reaches is what the server
finds at the start of the cast, and nobody else is hit by it.

#### Scenario: A far healer

- **WHEN** a far player who is a stranger heals the viewer
- **THEN** the viewer gets this cast, and not the next one at somebody else

### Requirement: Whole at any distance: game masters and observers

The server SHALL show every player whole to a game master and to an observer of a fight.

#### Scenario: A game master watches a siege

- **WHEN** a game master stands at the edge of a crowd of 2,500 players
- **THEN** the game master's client gets every event about all of them

### Requirement: Large groups see each other like strangers

The server SHALL NOT show a player whole to a far viewer because both are in the same command channel, clan or alliance.

#### Scenario: Another party of the command channel

- **WHEN** a far player of the viewer's command channel, but of another party, hits a monster
- **THEN** the viewer does not get the hit

### Requirement: An NPC is shown whole

The server SHALL send every event about an NPC, an epic boss included, to all of its viewers, however many they are.

#### Scenario: An epic boss casts

- **WHEN** an epic boss with 2,500 players around it casts a skill
- **THEN** all 2,500 clients get the cast

### Requirement: A summon is shown like its owner

The server SHALL show a pet or another summon whole to everybody who sees its owner whole; for all others the rules of a far viewer apply to it, wherever it stands.

#### Scenario: The pet of a stranger

- **WHEN** the pet of a far player bites a monster
- **THEN** the viewer does not get the bite

### Requirement: The crowd rules change nothing but the picture

The crowd rules SHALL NOT change what the server computes: who is hit, the damage, who may be selected or attacked, and whom an area skill reaches.

#### Scenario: Attacking somebody far away in a crowd

- **WHEN** a player selects a far player and attacks
- **THEN** range, line of sight, hit and damage are the same as without a crowd
