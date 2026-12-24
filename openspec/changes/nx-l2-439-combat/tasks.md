# Tasks

## 1. Before the change (delivery 0, tests only)

- [x] 1.1 `measureFights` on the booted server with a real character and two clients: a blow with a sword, the same with soulshots, with dual swords, a bow and a pole on three, a monster's blow on a player, a cast on one target and at all around. Time
      and bytes. Not JMH: it starts a JVM for each measurement, which here is a server with its database, and without the server a character is made of mocks.
- [x] 1.2 Two versions in turns in one job, the first pair thrown away. The same code against itself in 30 pairs: every blow together -0.4 % ± 1.9, every cast together +2.2 % ± 2.4, a single scene ± 2 to 9 %, bytes within 1 %. Six
      pairs are too few (± 8 to 14 % for a scene). A change is judged by the two totals; a single scene only by its bytes and by a jump over 15 %.
- [x] 1.3 Recorded fights on the booted server, fixed seed, golden file for attacker, target and stranger: every way to strike, a kill, a death, a resurrection, a cast finished and a cast cancelled.
- [x] 1.4 The places where the order breaks silently: the target dies, and leaves, between the swing and the landing; a master dies with a pet out; a death in a duel and in the olympiad; a cast interrupted by a stun.

The order is the one in which a player of protocol 557 is stuck. Every delivery serves both protocols and takes a train of its own.

## 2. Death and the way back (delivery 1a)

- [x] 2.1 Before anything moves, a commit of its own: `CreatureDied` right after the creature is marked dead, items still in the bag and effects still on. Tests: fishing, Kratei's Cube and Underground Coliseum end as before,
      also when the killer dies in the same pass; a listener that throws cuts off neither the other listeners nor the steps of the death. `docs/specs/003-engine-core/entities.md` says so.
- [ ] 2.2 `Death`: common steps, exp loss; what falls out of the bag is a call to a class of the loot slice, made only without a cursed weapon or a flag; the rest of `Player.die`.
      What a death changes of its player (experience, items, karma, penalty) is one step of the world and one save; a crash test ends the server during deaths, not only after them. The order in which others learn of a death
      (hits that wait, a summon, siege, olympiad, quests) is written down and held by a test. The measured scenes with many deaths take no longer than before.
- [x] 2.3 `ReturnToRestartPoint` against what was offered; a test for a point not offered, one no longer allowed, and a siege attacker who waits.
- [x] 2.4 `DeathShown`, `Revived` and `ReturnToRestartPoint` for both protocols; `sendStatus` before the first two.

## 3. Hit (delivery 1b)

- [x] 3.1 `Attacks`, `Swing` and `Blow`: when a creature may strike, what its blows do, how they land; the five copies of a hit are one.
- [x] 3.2 `AttackStarted`, `AttackStanceChanged`, `AttackTarget`; the packets of 267 as mappers, bytes unchanged. For the client of protocol 557 too.
- [x] 3.3 Benchmarks, recorded fights, limits of `EntityFacadeSizeTest` lowered.
- [ ] 3.4 Once the casts are in: the names of `Creature` that only pass a call on go, and who holds the stance (`AttackStanceTaskManager` and the AI both know it today) is `combat` alone.

## 4. Casts (delivery 2)

Two steps, one owner, apart from the hit. `makeTriggerCast`, `breakCast`, `abortAttack`, `getAttackEndTime`, `getBowAttackEndTime` and `rechargeShots` are called across the border: nobody renames one without the other.
`callSkill` stays as it is.

First what is shown without a cast:

- [x] 4.1 `GaugeShown` in place of `SetupGauge`, first of all, since a bow that reloads needs it.
- [x] 4.2 `SkillAnimationPlayed` where a skill is shown and nobody casts. The kind `ANIMATION` in `CrowdRulesTest` and in the
      requirement about the fight of strangers of `game/client-view/crowd`: which of soulshots, potions, cubics and souls it takes over.
- [x] 4.3 `Cooldowns`; `CooldownsShown`.

Then the casts:

- [x] 4.4 `Casts` with one cast object, conditions, start, launch, hit and one end with its outcome; `SkillEngine` applies the hit.
- [x] 4.5 `CastStarted`, `CastLaunched`, `CastCancelled`, `UseSkill`; `Replication.emit` with targets.
- [x] 4.6 A death ends the cast before items drop and effects are taken: test, also for a monster whose AI was detached.
- [x] 4.7 A side cast stops neither an attack nor a walk (#439, #484), a commit of its own: tests for the arrival at a target and for a route with turns.
- [x] 4.8 An item skill does not wait (#443), a commit of its own.
- [x] 4.9 The filter for a `LinkedList` in `Skill.getTargetList` goes (#414): it never runs, and switched on it would take the players away from the only two skills it is about, which are meant for them.

## 5. Questions and resurrection (delivery 3)

- [x] 5.1 `QuestionAsked`, `AnswerQuestion`; the nine places that ask use it; tests for a second, a late and a foreign answer.
- [x] 5.2 The offer of a resurrection leaves `Player` (`Resurrections`): open as long as its question is.
- [x] 5.3 The death penalty, the experience a death has cost and playing dead leave `Player`: `DeathPenalty`, `LostExp`, `FakeDeaths`.

## 6. Health and what can be hit (delivery 5, before the icons)

The order from here: 5.3, 2.2, this section, the icons, 3.4, the proof. A door is the first kind on it: it has health and a defence and no effects, casts or movement, so it shows what the interface does not need.

- [x] 6.1 The page of the design, accepted before code, with the cost of a hit before and after: health is read more often than anything else.
- [ ] 6.2 `Vitals` with the health, mana and CP of a creature. It is written only by itself, by healing and by the damage; the names that read it stay on `Creature`.
- [ ] 6.3 `Damage`: one method in place of the 15 overrides that take health, and `DamageRule` for walls, flags and wards, in the order of a list. A property test holds old and new equal, also at the limits: less health than damage, no CP, a servitor about to die, a companion far away.
- [ ] 6.4 `Damageable`: a place, vitals and a defence.
- [ ] 6.5 `Door` on `WorldObject` with them (#350, with the owner of the doors).

## 7. Icons (delivery 4)

- [x] 7.1 `AbnormalsShown` in the replication phase; `DispelAbnormal`.

## 8. Proof and docs

- [ ] 8.0 The reads of health go through `vitals()`: one mechanical commit when the other lanes are quiet.
- [ ] 8.1 Benchmarks of the sum of all deliveries against dfb70a9af.
- [ ] 8.2 `combat` and `skill` in `wiring-layout.md`; the capabilities in `docs/CLAUDE.md`; the terms cooldown, cast-launch and question in the glossary.
