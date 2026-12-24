# Design: the leader of a clan

1. **Leadership is stored once, in the row of the clan.** The change of a leader is therefore one row, whoever of the two is in the game, away or on the loading screen, and a crash leaves either the old leader or the new one. Rejected: storing the first rank with the character and saving two characters with the clan, which keeps the same fact in three rows.
2. **What each of the two gains and loses in the game follows when they are in the world:** siege skills, clan skills of their social class, items only a leader may wear. Whoever enters later gets it by entering.
3. **A named member who has left is named no more,** in the same save in which the clan forgets them. A character in a clan cannot be deleted, so a deleted one has left before.

## What is standard

Systems of spec 003, the saves of its persistence chapter.

## Threat model

A player with a changed client who sends any dialog command at any time. They want to lead a clan, or make somebody lead it, without being its leader. Out of scope: a leader who names the wrong one.

## Open questions

None.
