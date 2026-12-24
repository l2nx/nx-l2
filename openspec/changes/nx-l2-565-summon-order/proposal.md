# Orders to a servitor and a pet

## Why

- A player of the 557 client sees its summon and cannot command it: a servitor stays until it dies, nobody can call a pet back.
- The rules sit in a packet class of High Five, a hundred cases by number, and some refusals leave the client without an answer.

## What Changes

- New capability `game/chronicle/summon-order`: one command for both protocols, and a table instead of the cases.
- Every refusal is told.
- A starving pet that does not obey is told of as such; until now the player got the message about the window of a siege.
- A baby pet can be switched back from the state in which it uses no skills.

## Impact

- **Code:** new slice `pet`; `RequestActionUse` keeps the workshops and the airship.
- **Protocols:** the action packet of both (0x56). The numbers of the actions are the same in both clients.
- **Players:** as above. No table, no setting.

## Out of scope

- The bag of a pet for the 557 client: its list, giving to it, feeding it. A pet eats what it carries.
- About 30 actions only the 557 client has, for summons High Five does not know: refused.
- How a summon attacks, moves and casts.
