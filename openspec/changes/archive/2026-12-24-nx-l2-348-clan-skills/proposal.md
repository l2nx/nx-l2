# One rule for the skills a clan gives

## Why

- A member has other clan skills online than after the next login (#471). A skill the clan learns goes to everybody in the game, the academy included; the login gives it only to those whose social class is high enough.
- A new clan level, a new captain or leader, nobility and a move between subunits change the social class or the subunit, and the skills follow only at the next login.
- The skills are most of what is left in `Clan`.

## What Changes

- The skills of a clan are kept by `ClanSkills` and given by `ClanSkillGrants`; `Clan` has neither.
- One rule for all cases, that of the login: what the skill tree asks of the social class. It is applied again whenever the class or the subunit of a member may have changed.
- A learned skill is told by the list of clan skills, which followed at once anyway, for both clients.

## Impact

- **Code:** `Clan` loses its skills; two packets of the High Five client go.
- **Players:** nobody has other skills after a login than before. Until then, an ordinary member no longer has the skills their class does not allow, and has those of a new class at once.
- **Data, API, other repositories:** none.

## Out of scope

- The skills of residences: they do not ask for a social class.
- Which skill asks for which class: that is data.
