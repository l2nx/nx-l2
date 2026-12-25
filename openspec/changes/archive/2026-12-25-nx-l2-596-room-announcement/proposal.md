# A party room is announced to the whole server

## Why

- The 557 client has a button with which the owner of a party room announces it to everybody online. The server ignores it.

## What Changes

- The capability `game/party/matching-room` gets the announcement: who may make it, how often, and who reads it.
- A High Five player, whose client has no such window, reads it as a shout of the owner in its own language.

## Impact

- **Code:** slice `matching`, `RoomAnnouncements`; the chat ban and the word filter get classes of their own, since they hold for more than the chat now.
- **Protocols:** the client names each field of the answer; no real one confirms it.
- **Load:** an announcement goes out in portions of 500 players within the share of mass work, so ten thousand players do not make a long pass.
- **Settings:** none. How often the retail server allows it is **not known**; the numbers are ours.

## Out of scope

- The history of announced rooms, another window of the 557 client.
