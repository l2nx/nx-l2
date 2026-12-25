# Tasks

The tasks 3.3, 5.2 and 5.4 need 2.1 and what stands before them in their group; 5.2 and 5.4 need 2.2 as well. Group 4 needs nothing, group 6 needs
group 1. Group 7 comes last.
Every converted script: the outcomes are read from the old class before it is replaced, `main` goes, and the script is broken once on purpose: a
test turns red for that reason (design §11).

## 1. The handlers of the sale of buffs move

- [x] 1.1 `git mv` of `custom/SellBuff/SellBuffBypassHandler.java` to `handlers/bypass/npc/SellBuffLink.java`, of
      `custom/SellBuff/SellBuffCommandHandler.java` to `handlers/chat/commands/voiced/SellBuff.java` and of `SellBuffBypassHandlerTest` to
      `SellBuffLinkTest` beside the first, with nothing but the package line and the name of the class changed, as a commit of its own; their
      line on the page `trade.md` of the feature map goes with it

## 2. The script API

- [ ] 2.1 `Click.input`, `Click.open` with markup, `Click.openOnBoard` and `ScriptRegistration.link` with `PageClick`, with the fixture
      `PlayerPlay` and `ScriptLinksTest` (design §2). Needs the task `summon-hooks` of the change `nx-l2-384-npc-scripts`, which changes
      `ScriptRegistration`
- [ ] 2.2 `ScriptRegistration.players` with `PlayerHooks`, and `PlayerHooksTest` (design §2). Needs 2.1

## 3. The castle

- [ ] 3.1 `CastlePayments` in the slice `residence`, with a test of its own (design §3.2)
- [ ] 3.2 `CastlesAtWar` in the slice `siege` and `TeleportLists.send`, each with its test (design §2)
- [ ] 3.3 `CastleChamberlain` on the script API with the table `CastleGrounds`, its test rewritten; the test of the links on the started server
      skips a link with a place in it (design §3, §11). Needs `NpcHooks.manorMenu` of the change `nx-l2-384-siege-npc-scripts`
      and `FortContracts.answerOf` of `nx-l2-384-dungeons-2` as well

## 4. Three small scripts and the certificates

- [ ] 4.1 `EchoCrystals` on the script API, with a test of its own (design §5)
- [ ] 4.2 `ShadowWeapons` on the script API, with a test of its own: 102 NPCs (design §6)
- [ ] 4.3 `RaidBossSpawnManager.bossIds` and `placeOf`, and `RaidbossInfo` on the script API, with their tests (design §7)
- [ ] 4.4 `CertificateCheck` in the slice `skill` with its test; `SubClassSkills` and its test go, with its name on the page `character.md` of
      the feature map (design §9)

## 5. The two scripts that are off

- [ ] 5.1 `ClassMasterTerms` and `ClassMasterServices` in the slice `subclass`, with their tests (design §4)
- [ ] 5.2 `ClassMaster` on the script API, its test rewritten (design §4)
- [ ] 5.3 `CollectedLooks` in the slice `item`, with a test of its own; `Transmogs` lets it read the looks (design §8)
- [ ] 5.4 `Transmog` on the script API, with a test of its own; three links of its page `900009-03.html` (design §8)

## 6. The sale of buffs

- [ ] 6.1 `SellBuffLink` and `SellBuff` are plain handlers (design §10)
- [ ] 6.2 `MasterHandler` lists both when the setting is on, each at the end of its list

## 7. On the merged tree, after groups 1 to 6

- [ ] 7.1 The architecture tests of `chronicles/high-five/boot`: the nine files leave the frozen list of old scripts and any other of
      `archunit-store` they stand in; `MOST_VIOLATIONS` goes down by as many lines, `STATIC_LOOKUPS` and `SINGLE_WRITER_TYPES` are set to the
      numbers found; `CastleChamberlain` and `ClassMaster` leave `ScriptRules.TAKE_AND_GIVE_BY_THEMSELVES`, `EchoCrystals` stays on it
- [ ] 7.2 Spec 015, D2 and D12, names typed input, links of no NPC and the hooks for any player. `docs/runbooks/script-conversion.md`: "Known to
      be missing" loses both, "Old and new" gets `Click.input`, `ScriptRegistration.link`, markup and `players()`
- [ ] 7.3 The server starts with the six scripts and without the other three, and every link of their pages has a handler (`boot:test`)
