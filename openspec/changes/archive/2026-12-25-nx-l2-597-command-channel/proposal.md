# The command channel

## Why

- A player of the 557 client can neither form a command channel nor sees one: the packets are dropped.
- The Strategy Guide gives the right to form a channel and is never spent, so one book is enough for ever.
- The leader who forms a channel is told so twice, and so is the leader of a party that comes in.

## What Changes

- New capability `game/party/command-channel`: who forms one, how parties come and go, what the members see of it.
- Four commands and six events for both protocols; four packet classes of High Five go.
- Forming a channel takes one Strategy Guide from a leader who has no other right to it. That the retail server took it is **not confirmed** ([#597](https://github.com/l2nx/nx-l2/issues/597)).
- Only forming a channel needs the right. Its leader takes further parties in without asking for it again: the book is spent, and the leadership may have passed to somebody without the right.
- An invitation that is refused is answered each time; a name nobody has, or of the own party, was silent.

## Impact

- **Code:** slice `party`; `CommandChannelRules` answers why not, for the invitation and for the answer alike.
- **Protocols:** no real client confirms the layouts of the 557 answers.
- **Players:** as above. No table, no setting.

## Out of scope

- A limit on the size of a channel and what fewer than five parties may do: [#600](https://github.com/l2nx/nx-l2/issues/600).
- Matching rooms for command channels: [#595](https://github.com/l2nx/nx-l2/issues/595).
- Loot and experience of a channel, and which skills reach it.
