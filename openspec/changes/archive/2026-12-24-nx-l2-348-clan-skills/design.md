# Design: one rule for clan skills

1. **The rule is that of the login.** The skill tree names the lowest social class for each skill. The other rule read a field of the skill that none of the 22 clan skills has, so it let everybody have everything. What the login gives, of the skills a clan of that level can learn, counted from the data:

   | Clan level (can learn) | Academy | Knights | Guard | Main unit | Leader |
   | ---------------------- | ------- | ------- | ----- | --------- | ------ |
   | 5 (4)                  | 3       | -       | -     | 3         | 4      |
   | 6 (9)                  | 3       | -       | 5     | 7         | 9      |
   | 7 (17)                 | 4       | 6       | 8     | 11        | 17     |
   | 8 (22)                 | 4       | 8       | 12    | 21        | 22     |
   | 11 (22)                | 4       | 22      | 22    | 22        | 22     |

2. **A change compares, it does not add.** `refresh` works out what a member should have and takes or gives the difference; without one nothing is sent. Rejected: giving and taking for each kind of change, which is how the two rules came apart.
3. **A change of the whole clan goes member by member** through the common queue of mass work: a new level sends up to 220 lists of skills.
4. **Nobody gets clan skills during an Olympiad game.** They are taken before it and given after it, by the same rule.

## What is standard

`MassWork` for work that grows with a clan, components and systems of spec 003.

## Open questions

None.
