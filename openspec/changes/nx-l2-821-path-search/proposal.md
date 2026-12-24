# The way around an obstacle is searched off the world loop

## Why

When something stands on the straight way to the place a player has clicked, the server searches a way around it. It does so on the world loop, inside the command that moves the
player, and everybody else waits for the end of the search. In a siege with 1,000 load bots this is the largest single piece of the loop's work: 15 % of its samples with the rules of
the crowd and 24 % without them, and all but one of 1,018 samples come from clicks on the ground ([#821](https://github.com/l2nx/nx-l2/issues/821)). The loop is far from full today
(11 to 17 % busy), but the share grows with the players who walk around walls, and one search takes up to 2 ms of a pass.

## What Changes

- The search for a click on the ground runs on two threads of its own. The world loop hands it out and goes on; the player sets off when the answer is back.
- A newer click replaces the one that waits. An answer nobody waits for any more is dropped.
- If too many clicks wait at once, a player walks as far as the straight way is open, as one who clicks too often does today.
- Which way is found, and what a closed door does to a walk, does not change.

## Impact

- **Code:** `movement/Routes`, a small class for the two threads in `movement`; nothing in `engine/geo`, whose search already belongs to the thread that runs it and knows no doors.
- **Players:** a walk around an obstacle begins up to about 5 ms later, a straight one as today. Nobody waits for the search of somebody else.
- **Memory:** 20 MB for each of the two threads `[C]`, once ways of every length have been searched.
- **Data, API, other repositories:** none.

## Out of scope

- **Monsters.** Their searches go in pieces of at most 5 ms in 10 already ([#364](https://github.com/l2nx/nx-l2/issues/364)) and had no sample in the siege. The same threads can take them when a
  measurement asks for it.
- **Summons, and players who walk to somebody** to talk, trade, pick up or cast: one sample of 1,018. Why each of them stays is in the design.
- **A search that finds more with fewer cells** is [#829](https://github.com/l2nx/nx-l2/issues/829) and comes first; a faster queue inside the search is weighed in the design and can come later.
