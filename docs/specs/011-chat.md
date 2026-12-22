# 011 — Chat

What players, NPCs and the server say, who hears it, and how a GM listens in. Slice `chat`
([wiring and layout §4](003-engine-core/wiring-layout.md#4-layout)), issue
[#315](https://github.com/l2nx/nx-l2/issues/315), [#382](https://github.com/l2nx/nx-l2/issues/382).

## 1. Lines

| Who speaks | Domain call | View event | High Five packet |
| --- | --- | --- | --- |
| a player | `ChatService.deliver` | `ChatMessage` | `CreatureSay` (`Say2`) |
| the server | `ChatService.notice`, `World.broadcastToAllOnlinePlayers` | `ChatMessage` | `CreatureSay` |
| an NPC | `Npc.say`, `Npc.sayTo` | `NpcSpoke` | `SNpcSay` |

- **D1. An NPC speaks through its facade.** `Npc.say(type, line)` reaches the players whose clients have the NPC,
  `sayInRange(range, type, line)` those of them in range, `sayTo(player, type, line)` one player. A script names what
  is said, never a packet or an audience list. A summon speaks the same way (`Summon.say`). An NPC nobody sees (an
  ownerless trap) has no viewers; its script addresses the players near it with `sayTo`.
- **D2. A line is a text or a client string.** `NpcLine` is sealed: `Text(String)` and `Localized(NpcStringId,
  parameters)`. The client shows a localized line in its own language; the parameters fill `$s1`, `$s2`.
- **D3. `NpcStringId` moves to the root of `chat`** and stays the key of a line. It lists the strings of the High Five
  content, which scripts are written against, so it belongs to the chronicle, not to a protocol; the adapter of another
  client maps the id to its own table.
  - **Rejected: a domain key per line,** as `MessageKey` is for system messages. The table has 5,694 strings and the
    code uses 593 of them; a second set of names would have no consumer.
- **D4. The mapper localizes.** With `MultilingualSupport` a viewer with another language gets the translated text
  instead of the id, as the legacy packet did. The event is the same for every viewer.
- **What a client of another protocol gets.** `NpcSpoke` carries the handle, the template and a line with its id, its
  parameters and, through `NpcStringId.getText`, the English text: an adapter whose client lacks the string sends the
  text. Channel codes and the NPC id offset live in the mapper of each protocol.
- **D5. A line of the server is a server notice:** `ChatMessage.ofServer` has handle 0 and the shown name, if any. It
  goes to the player's port, not through `ChatService.deliver`, so it is not snooped.
- **A whisper carries what its speaker is to the receiver:** `ChatMessage.whisper` holds the level, friend, same clan,
  same alliance and game master, `null` on every other channel. Client 557 shows them, the High Five client does not
  ([008 §8](008-network.md#8-ports-and-protocol-adapters)).

## 2. Snooping

- **D6. A GM hears what players write to the snooped player:** every line that goes through `ChatService`, petition and
  GM chat included. NPC lines and announcements, which Mobius forwarded too, are not: snooping serves to judge how
  players talk to each other, and the NPC lines of a busy place drown that.
- **D7. `SnoopQuit` is the command `StopSnooping(playerHandle)`,** and a forwarded line is the view event
  `LineSnooped` (whose window, the line).
- **D8. Who listens to whom is state of the slice** (`Snooping`), not of the player; leaving the world ends it both
  ways.
- The forwarded line goes to the GM's port directly, so two GMs who snoop each other do not loop. The GM gets the line
  in the chat as well as in the snooping window.

## 3. What players notice

Differences from the packets that were replaced, kept on purpose:

- Lines of a petition, the capture-the-flag event and other notices carry no object id of a sender.
- Quest Lost and Found: the escort's lines are heard by everybody near; they went to the NPC itself before.
- The new beast of the Beast Farm is heard; its line was sent after the old one had lost its viewers.
- With another language on, lines sent as `CreatureSay` are translated too, and `$s1`, `$s2` are filled with the values
  (the list was printed into `$s1` before).
- The starter of the custom race speaks as the NPC it is, not under the name "Start".
- `//targetsay` works on players and NPCs, no longer on summons and doors.
- The chat of fake players is gone (canned answers of an NPC that looks like a player, off by default). A whisper to one
  is refused as by a player who refuses messages.

## 4. Out of scope

- The calls of ferries and airships (`scripts/vehicles`): the client names the speaker by a system string. They move
  with the `vehicle` slice, and `CreatureSay` goes with them.

## 5. Channels

Status: design, issue [#382](https://github.com/l2nx/nx-l2/issues/382).

Today a channel is a script: fourteen classes that repeat the ban, jail and level checks, each a little differently, and
send the line themselves. Shout, trade and the hero channel walk every player online for every line.

```java
/** One channel of the chat, as data. The module that owns its audience registers it. */
@Builder(toBuilder = true)
public record ChatChannel(
        ChatType type,
        /** What the speaker is told when the channel is not his; {@code null} lets him speak. */
        Function<Player, ChatRefusal> entry,
        IntSupplier minLevel,
        ChatPace pace,
        ChatAudience audience,
        FactionRule factions) {}
```

- **D9. `SendChat` does everything channels have in common, once and in one order:** length and markup of the line, chat
  ban, jail, `entry`, level, `pace`; then it takes the audience, drops who ignores the speaker, applies the faction rule
  and delivers. A channel can neither skip a check nor deliver by itself.
- **D10. The owner of the audience registers the channel** as a Spring bean: `party` its three party channels and the
  match room, `clan` clan and alliance, `siege` the battlefield, `petition` its two. `chat` owns what belongs to nobody:
  general, shout, trade, hero. Two beans for one type, or a type of the client without a bean, fail the start.
- **D11. A whisper is no channel.** It has one named receiver and rules about him (refuses messages, is offline, sits in
  jail). It is the second branch of the command, after the same checks of the speaker.
- **D12. A dot command is taken out before the channel is chosen** by the shared parser `CommandLine`, whatever the
  player's ban or jail, as today. Only general chat is searched for one.
- **D13. A regional channel costs its listeners.** Shout and trade ask `World.forEachPlayerInMapRegion`. The method comes
  with this delivery and may walk the players at first; the index behind it is a change of `World`.
- **D14. A new chronicle or client adds a channel by a bean,** not by a branch in the command.

| Channel | Who speaks | Who hears | Level | Pace | Factions |
| --- | --- | --- | --- | --- | --- |
| general | everybody | who sees the speaker within 1,250 | `MinimumChatLevel` | none | the other side gets scrambled text |
| shout | everybody | the map region and instance, or the server | `MinimumChatLevel` | global, server-wide only | own |
| trade | everybody | as shout | 20 | as shout | own |
| hero | heroes, game masters | the server | none | hero, 10 s | own |
| party, clan, alliance | members | members online | none | none | all |
| command channel, two types | leader, party leaders | its members | none | none | all |
| match room | members | members | none | none | own |
| battlefield | a side while the channel is open | the same side | none | none | all |
| petition, two types | the two of a consultation | the same two | none | none | all |

**What players notice.** The scripts disagree on small things; one rule for all replaces them:

- A jailed player cannot use the battlefield channel either; it was the only one without the check.
- The match room and the battlefield respect the ignore list of the listener.
- A shout reaches players the speaker himself ignores. Only shout held them back.

**Rejected**

- **An interface with one class per channel,** as today with less text in it: a class can again do more than it should.
- **Channels in a config file:** the audience and the entry are code; the numbers that owners of a server change are
  already in the configuration.

**Cost.** General chat: the players around, as today. Shout and trade: the players of one region instead of all online.
The hero channel reaches everybody by design, one line in 10 seconds per hero.
