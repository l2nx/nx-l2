# Design

Each repair comes after the conversion of its script and changes only that script and its test. Each test is red before the repair.

## 1. Dragon Valley: the points of a party (#905)

The points of a class are whole tenths (`int`): 15 for the Arcana Lord, -6 for the three healers, and so on, the table of the conversion
times ten. The sum is an `int`; 10, 20 and 30 give Morale Boost of level 1, 2 and 3. Nothing else changes: who counts, the distance, the
party of three.

The test plays the party of the issue (Hell Knight, Archmage, Doomcryer) in every order, and the sums at 20 and 30.

Rejected: rounding the `double` sum (it hides the cause and needs a tolerance somebody has to choose).

## 2. Monastery of Silence: the captain (#903)

The one flag `isBusy` had two meanings. They become two:

- `hasCalled`: the captain has called its knight. Set by the call, never cleared: one knight in its life.
- quiet: a timer of ten seconds after a cry at the scarecrow. While it runs the captain does not cry out again, whichever scarecrow looks.

A captain that has called its knight may still cry out in training; a cry has no effect on the call.

> 🤖 Machine decision, 2026-12-25: one knight in the life of a captain, instead of one knight for each time it becomes quiet again. The old
> script cleared the flag of the call only by the slip of the cry. Not validated by a human.

## 3. Monastery of Silence: the Ascetic (#904)

After the 20 seconds the Ascetic stops watching, whether its 3 % came or not, so the next blow of the player it hates most makes it watch
again. Nothing else changes: the chance, the skill, and the way by the aggression range.

## 4. Secret Area: the page of the entry (#906)

After `area.enter` the script opens `32566-01.html` only for a player who is inside (`area.isInside(player)`). Who is refused gets the
message of the common entry and no page. The common entry is not changed.

## Open questions

None.
