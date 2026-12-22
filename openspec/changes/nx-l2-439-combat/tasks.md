# Tasks

## 1. Before the change (delivery 0, tests only)

- [x] 1.1 `measureFights` on the booted server with a real character and two clients: a blow with a sword, the same with soulshots, with dual swords, a bow and a pole on three, a monster's blow on a player, a cast on one target and at all around. Time
      and bytes. Not JMH: it starts a JVM for each measurement, which here is a server with its database, and without the server a character is made of mocks.
- [ ] 1.2 Two versions in turns in one job, the first round thrown away: what the measurement can tell apart, by comparing dfb70a9af with itself.
- [x] 1.3 Recorded fights on the booted server, fixed seed, golden file for attacker, target and stranger: every way to strike, a kill, a death, a resurrection, a cast finished and a cast cancelled.
- [x] 1.4 The places where the order breaks silently: the target dies, and leaves, between the swing and the landing; a master dies with a pet out; a death in a duel and in the olympiad; a cast interrupted by a stun.

## 2. Hit and death (delivery 1)

- [ ] 2.1 `Attacks` with swing, blows, landing and stance; the five copies of a hit are one.
- [ ] 2.2 `AttackStarted`, `AttackStanceChanged`, `AttackTarget`; the packets of 267 as mappers, bytes unchanged.
- [ ] 2.3 `Death`: common steps, exp loss, dropped items; `DeathShown`, `Revived`; `sendStatus` before both.
- [ ] 2.4 `ReturnToRestartPoint` against what was offered; a test for a point not offered, one no longer allowed, and a siege attacker who waits.
- [ ] 2.5 Before anything moves, a commit of its own: `CreatureDied` right after the creature is marked dead, items still in the bag and effects still on. Tests: fishing, Kratei's Cube and Underground Coliseum end as before,
      also when the killer dies in the same pass; a listener that throws cuts off neither the other listeners nor the steps of the death. `docs/specs/003-engine-core/entities.md` says so.
- [ ] 2.6 Benchmarks, recorded fights, limits of `EntityFacadeSizeTest` lowered.

## 3. Questions and resurrection (delivery 2)

- [ ] 3.1 `QuestionAsked`, `AnswerQuestion`; the nine places that ask use it; tests for a second, a late and a foreign answer.
- [ ] 3.2 Resurrection, death penalty and feigned death leave `Player`.

## 4. Casts (delivery 3)

- [ ] 4.1 `Casts` with one cast object, conditions, start, launch, hit and one end with its outcome; `SkillEngine` applies the hit.
- [ ] 4.2 `CastStarted`, `CastLaunched`, `CastCancelled`, `SkillAnimationPlayed`, `GaugeShown`, `UseSkill`; `Replication.emit` with targets. The kind `ANIMATION` in `CrowdRulesTest` and in the
      requirement about the fight of strangers of `client-view-crowd`: which of soulshots, potions, cubics and souls it takes over.
- [ ] 4.3 A death ends the cast before items drop and effects are taken: test, also for a monster whose AI was detached.
- [ ] 4.4 A side cast stops neither an attack nor a walk (#439, #484), a commit of its own: tests for the arrival at a target and for a route with turns.
- [ ] 4.5 An item skill does not wait (#443), a commit of its own.
- [ ] 4.6 The filter for a `LinkedList` in `Skill.getTargetList` goes (#414): it never runs, and switched on it would take the players away from the only two skills it is about, which are meant for them.

## 5. Cooldowns and icons (delivery 4)

- [ ] 5.1 `Cooldowns`; `CooldownsShown`.
- [ ] 5.2 `AbnormalsShown` in the replication phase; `DispelAbnormal`.

## 6. Proof and docs

- [ ] 6.1 Benchmarks of the sum of all deliveries against dfb70a9af.
- [ ] 6.2 `combat` and `skill` in `wiring-layout.md`; the capabilities in `docs/CLAUDE.md`; the terms cooldown, cast-launch and question in the glossary.
