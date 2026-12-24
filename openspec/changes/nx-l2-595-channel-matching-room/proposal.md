# Matching rooms for a command channel

## Why

- The leader of a command channel looks for more parties in a room of its own. Both clients have the window for it, and the server has no such rooms: a 557 client sees an empty list, a High Five client gets no answer.

## What Changes

- New capability `game/party/channel-matching-room`: who opens a room for a channel, who is in it, what ends it.
- Eight commands and six events for both protocols, and the chat of the room.
- The leader of a channel who opens a party room gets the room of the channel first: the High Five client has no other button for it.
- A party says whenever somebody comes, goes or leads it now, and a channel whenever a party comes or goes.

## Impact

- **Code:** slice `matching`, `ChannelRooms` beside `MatchingRooms`; `Party` and `CommandChannel` publish `PartyChanged`.
- **Protocols:** the fields are those the window of the client reads. Their order in the answers is **not confirmed** by a real client.
- **Players:** a channel ends when the party of its leader leaves it; before, it went on under somebody outside. The leader of a channel no longer opens a party room with its first click. No table, no setting.

## Out of scope

- The announcement of a party room to the whole server: [#596](https://github.com/l2nx/nx-l2/issues/596).
