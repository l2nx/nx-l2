# Design: every request between players in one place

1. **An open request blocks nothing, not even deals with items.** The window of an exchange reads the items of both when it opens, and an offer is checked again every second and at the end, so what happens to an item while the
   question is open does no harm. Rejected: keeping both from their items while an exchange is asked for, as before, because anybody nearby can ask again and again.
2. **Who may bring a party into a command channel is one rule,** `CommandChannelRules`, for the invitation and the answer. The invitation tells which obstacle there is; the answer only that the invitation is no longer valid.
3. **`friend` begins as a slice** with its invitation and one rule for it, `FriendRules`. The list and the block list follow.

## What is standard

Components and records of spec 003. Nothing else is needed.

## Threat model

As in `nx-l2-party`: a player with a changed client who sends any packet at any time, and two of them together. New here: somebody who asks again and again to keep another player from acting.

## Open questions

None.
