# The three quests of the territory wars on the script API, the pomanders in the slice of the classes

## Why

Four more scripts still extend the old `Quest` classes (l2nx/nx-l2#384):

- The quests 147, 148 and 176 are among the last four that `QuestMasterHandler` starts by hand. They are short, and nothing holds them back.
- `SkillTransfer` is no script of an NPC. It gives the healers of the third class their Holy Pomanders and looks after them at each entry, and it
  extends `Script` only to be told when a class changes.

## What Changes

- `Q00147_PathtoBecominganEliteMercenary`, `Q00148_PathtoBecominganExaltedMercenary` and `Q00176_StepsForHonor` are rewritten under their names
  as `Script` and leave `QuestMasterHandler`.
- `SkillTransfer` goes. `HolyPomanders` in the slice `subclass` does its work (design §5).
- The common code gets one small thing, whether a territory war is on, and one new name, for the end of a quest without its sound (design §2).

Pages, items, steps and sounds stay as they are. What players may notice is in design §7.

## Impact

- **Code:** `chronicles/high-five/scripts` (the three quests, `Q00457_LostAndFound`, `QuestMasterHandler`, `features/SkillTransfer`), `chronicles/high-five/server`
  (`subclass`, `territory`, `quest`).
- **Settings, data, API, database, other repositories:** none. What is stored of the pomanders keeps its names.

## Out of scope

- `TerritoryWarSuperClass`, which counts the enemies and catapults for the three quests: it is rewritten with the territory war. It finds the
  quests by their names, and they keep them.
- `Q00255_Tutorial`, the last one in `QuestMasterHandler`.
- `HealerTrainer`, who takes the pomanders: it is on the script API already.
- Any change of the rules of these quests and of the pomanders.
