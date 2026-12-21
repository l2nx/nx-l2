# 011 — Chat

What players, NPCs and the server say, who hears it, and how a GM listens in. Slice `chat`
([wiring and layout §4](003-engine-core/wiring-layout.md#4-layout)), issue
[#315](https://github.com/l2nx/nx-l2/issues/315).

## 1. Lines

| Who speaks | Domain call | View event | High Five packet |
| --- | --- | --- | --- |
| a player | `ChatService.deliver` | `ChatMessage` | `CreatureSay` (`Say2`) |
| the server, a GM, an event | `ChatService.deliver`, sender handle 0 | `ChatMessage` | `CreatureSay` |
| an NPC | `Npc.say`, `Npc.sayTo` | `NpcSpoke` | `SNpcSay` |

- **D1. An NPC speaks through its facade.** `Npc.say(type, line)` reaches the players whose clients have the NPC,
  `say(type, line, range)` those of them in range, `sayTo(player, type, line)` one player. A script names what is
  said, never a packet or an audience list. A summon speaks the same way (`Summon.say`).
- **D2. A line is a text or a client string.** `NpcLine` is sealed: `Text(String)` and `Localized(NpcStringId,
  parameters)`. The client shows a localized line in its own language; the parameters fill `$s1`, `$s2`.
- **D3. `NpcStringId` moves to the root of `chat`** and stays the key of a line. It lists the strings of the High Five
  content, which scripts are written against, so it belongs to the chronicle, not to a protocol; the adapter of another
  client maps the id to its own table.
  - **Rejected: a domain key per line,** as `MessageKey` is for system messages. The table has 5,694 strings and the
    code uses 593 of them; a second set of names would have no consumer.
- **D4. The mapper localizes.** With `MultilingualSupport` a viewer with another language gets the translated text
  instead of the id, as the legacy packet did. The event is the same for every viewer.
- **D5. Server lines carry no sender.** `ChatMessage` with handle 0 and the shown name covers announcements and notices.

## 2. Snooping

- **D6. A GM hears what players write to the snooped player:** every line that goes through `ChatService`. NPC lines
  and server lines are not forwarded; they say nothing about the player.
- **D7. `SnoopQuit` is the command `StopSnooping(playerHandle)`,** and a forwarded line is the view event
  `LineSnooped` (whose window, the line).
- The forwarded line goes to the GM's port directly, so two GMs who snoop each other do not loop.

## 3. Out of scope

- The calls of ferries and airships (`scripts/vehicles`): the client names the speaker by a system string. They move with
  the `vehicle` slice, and `CreatureSay` goes with them.
- Chat channel handlers stay scripts.

## 4. Delivery

1. `NpcStringId` moves (`git mv`, imports only).
2. `NpcSpoke`, `Npc.say`, its mapper and record; the senders are converted; `NpcSay` is deleted.
3. Server lines as `ChatMessage`; `CreatureSay` remains in `scripts/vehicles` only.
4. Snooping: command, event, record; `FakePlayerChatManager` moves into the slice.

Golden bytes of `NpcSay` and `Snoop` are captured from the legacy packets first.
