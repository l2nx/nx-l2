# Wars between clans for both clients

## Why

- Declaring a war, ending it and the list of wars are packets of the High Five client. A clan led by a player of the 557 client cannot be at war by its own will.
- A war both clans have declared ends in two rows, each with its own save. A server that dies between the two leaves the war to one of them.
- The start and the end of a war send the whole window of the clan to every member of both.

## What Changes

- Declaring, ending and listing wars are commands of the slice `clan`; what the clients see are view events, for both protocols.
- The end of a war is stored for both clans in one commit.
- A clan whose enemy is dissolved sees at once that it is not at war any more.
- Whoever asks to end a war without the right is told so before the name of the clan is looked at.
- The members of both are told that their clan has changed, not the whole window.

## Impact

- **Code:** `clan` gets `ClanWars`, three commands and one event; four packets of the High Five client go, and the wars leave `ClanTable`.
- **Players:** a player of the 557 client declares and ends wars and sees them.
- **Data, API, other repositories:** none.

## Out of scope

- The points of a war and its states by time in the 557 client: High Five has neither.
- Surrender in the 557 client: what its packet holds is not known.
