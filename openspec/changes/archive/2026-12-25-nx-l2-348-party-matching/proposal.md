# Looking for a party

## Why

- A player of the 557 client opens the window that looks for a party, and the server does not answer.
- The button that joins any room does nothing: the server looks for a room with the number the client sends for "any".
- Both lists go out whole. With some thousands who look for a party a list does not fit a frame.
- The rooms are spread over three classes that a packet, the party and the player all change, so a room could outlive its owner.

## What Changes

- New capability `game/party/matching-room`: rooms, who looks for a party, and what a room has to do with the party of its members.
- Twelve commands for both protocols; ten packet classes of High Five go. The party publishes who joins, leaves and leads it and knows of no room.
- Both lists come in pages, 16 rooms and 64 players.
- A room nobody could enter, with its lowest level above the highest, is refused.
- The 557 client also finds players by class and name, and sees which reflections somebody may not enter yet.
- The second tab of its window, rooms of command channels, is answered with an empty list.

## Impact

- **Code:** slice `matching`; `entity.groups.matching` and `PartyMatchingRooms` go.
- **Protocols:** no real client confirms the layouts of the 557 answers.
- **Players of High Five:** who enters a room sees itself in the list at once; who opens the window again gets the buttons of an owner or a guest as it is one; the last member who leaves gets one message, not two; a member is shown in the region where it is, not where the owner is. No table, no setting.

## Out of scope

- Rooms for command channels: [#595](https://github.com/l2nx/nx-l2/issues/595).
- The announcement of a room to the whole server: [#596](https://github.com/l2nx/nx-l2/issues/596).
- The command channel itself.
