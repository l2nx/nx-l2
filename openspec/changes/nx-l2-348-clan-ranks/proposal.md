# Ranks and subunits of a clan for both clients

## Why

- Ranks, their rights, the places of members in subunits and the sponsors of the academy are packets of the High Five client. A leader who plays the 557 client cannot give a member a rank.
- A sponsor could be named for a member who is not in the academy, and ending one link could cut two others on one side each.

## What Changes

- Showing and setting ranks and their rights, showing a member, exchanging the places of two members and changing a sponsor are commands of the slice `clan`; what the clients see are view events, for both protocols.
- A sponsor needs exactly one of the two members in the academy, and a link ends only between the two it joins.
- A rank keeps only rights there are.

## Impact

- **Code:** `clan` gets seven commands and four events; seven packets of the High Five client go.
- **Players:** a leader and officers who play the 557 client manage ranks, subunits and sponsors.
- **Data, API, other repositories:** none.

## Out of scope

- Founding and renaming a subunit and naming its leader: the dialogs of the village master, which both clients have.
- The skills of a clan and its subunits.
