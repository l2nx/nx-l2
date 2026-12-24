# Whoever has headquarters or towers can be raised in a siege

## Why

- In the siege of a castle the server refuses every raise by a skill or an ordinary scroll, whatever the side of the dead has. The client has a text of its own for a missing base camp and for a destroyed guardian tower, which make sense only when a raise is possible otherwise.
- In the siege of a fortress and in a territory war nothing is asked but whether the dead take part. A mass resurrection asks no more than that anywhere.

## What Changes

- One rule for every siege, for a skill on one, on a clan and on a pet: an attacker is raised while its clan has headquarters, the defender of a castle while two of the three control towers stand. Whoever takes no part is not raised.
- The refusal names its reason with the text of the client.

## Impact

- **Code:** `siege/Raises` holds the rule; the condition of the skills and the target type of the mass resurrection ask it.
- **Players:** healers raise in the siege of a castle. In that of a fortress and in a territory war they no longer raise without headquarters, nor the defenders of a fortress.
- **Data, API, other repositories:** none.

## Out of scope

- The Battleground Blessed Scroll of Resurrection works without headquarters and towers, as before.
- Getting up by oneself: the restart points, the Charm of Courage, Salvation and Soul of the Phoenix.
