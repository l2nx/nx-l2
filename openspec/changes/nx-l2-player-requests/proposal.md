# Every request between players in one place

## Why

- The change `nx-l2-party` gave requests between players one place and moved the invitation to a party there. Exchange, duel, friend, matching room, command channel, clan and alliance still kept their state in `Player`, in two
  mechanisms.
- An open request of the older kinds kept the asked player from attacking, from social actions and from automatic shots. Anybody could do that to them by asking.
- What allows an invitation into a matching room or a command channel was not asked again when the answer came.

## What Changes

- All requests are kept by the slice `request`. `Player` loses four fields and eight methods, `RequestPartner` and `RequestKind` are gone.
- An open request keeps nobody from anything but another request.
- One limit holds for all requests: eight at once, then one in 3 seconds. Friend, duel, clan, alliance, matching room and command channel had none.
- Who was declined cannot ask the same player again for 10 seconds.
- An answer obeys the rules of the request. A couple gesture asks only about the distance again: it is shown and changes nothing.
- The recipe book opens at any time but during a cast: crafting asks for itself.
- Who asks for an exchange while one of the two is busy reads the same messages as for every other request.

## Impact

- **Code:** each kind is a record of its slice: `exchange`, `duel`, `friend` (new), `party`, `clan`. The packets of the High Five client stay, those of an exchange are commands already.
- **Players:** the bullets above.
- **Data, API, other repositories:** none.

## Out of scope

- The windows of these requests as commands and view events for both protocols: with the slice of each.
