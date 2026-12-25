# Requests between players in one place, and the party for both clients

## Why

- What one player asks another for lives in two mechanisms that do not know about each other. Somebody who is asked into a clan is asked into a party at the same moment, and gets both windows.
- A client of protocol 557 cannot be in a party: it can neither invite nor answer, and sees no member.
- The rules for an invitation are asked once, when it is sent. The answer may come 15 seconds later.

## What Changes

- A player is part of one request at a time, whatever it is about. Everybody learns whether they or the other one is busy.
- A player on the block list of another one is turned away at once and keeps nobody busy.
- An invitation to a party is answered under the same rules under which it is sent.
- A vote on how the party shares loot ends when somebody leaves the party.
- Inviting, answering, leaving, dismissing and naming the next leader are commands of the slice `party`, for both protocols.
- Second delivery: the window of the party, its members, their effects, summons and positions, and the vote on the loot are view events, for both protocols.

## Impact

- **Code:** new slice `request`; `party` gets commands and view events. The other requests (exchange, duel, friend, matching room, command channel, clan) move onto it one by one later.
- **Players:** the bullets above. The windows of the High Five client stay as they are.
- **Data, API, other repositories:** none.

## Out of scope

- The class `Party` stays where it is. Sharing loot and experience does not change.
- Questions the server itself asks a player (a resurrection, a summons) are no requests of players.
