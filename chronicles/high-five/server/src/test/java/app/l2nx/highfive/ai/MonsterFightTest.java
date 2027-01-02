/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.enums.npc.AISkillScope;
import app.l2nx.highfive.entity.actor.enums.npc.AIType;
import app.l2nx.highfive.entity.actor.holders.npc.AggroInfo;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.function.Consumer;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * What a monster does in a turn of a fight: the orders that come out for a scene and the numbers it draws. The rows hold
 * the behaviour, right or wrong, so that dividing {@link AttackableAI} changes none of it unseen.
 */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RAID_BOSS")
@ResourceLock("GameSettings.MONSTER")
class MonsterFightTest {
    static Stream<Arguments> scenes() {
        return Stream.of(
                scene("within its reach", s -> s.enemyAt(FightScene.REACH), "attack enemy"),
                scene(
                        "out of its reach",
                        s -> s.enemyAt(FightScene.REACH + 1),
                        "walk to enemy up to " + FightScene.REACH),
                scene(
                        "on its way it hits from twice as far",
                        s -> s.enemyAt(2 * FightScene.REACH).moving(),
                        "attack enemy"),
                scene("nobody to hate", s -> s.nobody(), "calm down"),
                scene("a dead enemy", s -> s.enemyAt(50).deadEnemy(), "forget enemy"),
                scene("an enemy out of sight", s -> s.enemyAt(700).hidden(), "walk to 700,0,0"),
                scene("an enemy out of sight and far", s -> s.enemyAt(6_000).hidden(), ""),
                scene(
                        "on its way around a wall, as far from its spawn as it may go",
                        s -> s.enemyAt(700).hidden().moving().spawnedAt(1_500),
                        "walk to 700,0,0"),
                scene(
                        "on its way around a wall, farther from its spawn than it may go",
                        s -> s.enemyAt(700).hidden().moving().spawnedAt(1_501),
                        "stop hitting, forget everybody, go to 1501,0,0"),
                scene(
                        "away from its spawn",
                        s -> s.enemyAt(50).spawnedAt(5_000),
                        "stop hitting, forget everybody, go to 5000,0,0"),

                // Somebody in its place. The first number is the chance, the others are where it goes.
                scene(
                        "circles around the enemy in 3 turns of 100",
                        s -> s.enemyAt(50).crowded().draws(2, 0, 0),
                        "walk to 30,-20,30"),
                scene(
                        "stays in the crowd in the others",
                        s -> s.enemyAt(50).crowded().draws(3),
                        "attack enemy"),

                // An archer.
                scene("a bow reaches 870", s -> s.is(AIType.ARCHER).enemyAt(870), "attack enemy"),
                scene("a bow reaches no farther", s -> s.is(AIType.ARCHER).enemyAt(871), "walk to enemy up to 870"),
                scene(
                        "an archer steps back",
                        s -> s.is(AIType.ARCHER).enemyAt(80).draws(99, 14),
                        "go to -300,-300,30"),
                scene("an archer stays", s -> s.is(AIType.ARCHER).enemyAt(80).draws(99, 15), "attack enemy"),
                scene(
                        "an archer steps back only from near",
                        s -> s.is(AIType.ARCHER).enemyAt(81).draws(99, 0),
                        "attack enemy"),

                // Skills by distance.
                scene(
                        "a skill of short range up to 150",
                        s -> s.enemyAt(150).shortRange(s.skill("smash", 200)),
                        "stop, cast smash on enemy"),
                scene(
                        "no skill of short range from 151",
                        s -> s.enemyAt(151).shortRange(s.skill("smash", 200)),
                        "walk to enemy up to " + FightScene.REACH),
                scene(
                        "a skill of long range",
                        s -> s.enemyAt(599).longRange(s.skill("bolt", 600)),
                        "stop, cast bolt on enemy"),
                scene(
                        "a skill of long range at its very end",
                        s -> s.enemyAt(600).longRange(s.skill("bolt", 600)),
                        "walk to enemy up to " + FightScene.REACH),
                scene(
                        "short range goes first",
                        s -> s.enemyAt(100).shortRange(s.skill("smash", 200)).longRange(s.skill("bolt", 600)),
                        "stop, cast smash on enemy"),
                // The data of the NPC narrows a skill. The second number picks the skill, the third is of 10,000.
                scene(
                        "a skill with half a chance",
                        s -> s.enemyAt(500)
                                .longRange(s.skill("bolt", 600, "Prob", 5_000))
                                .draws(99, 0, 4_999),
                        "stop, cast bolt on enemy"),
                scene(
                        "a skill that misses its half a chance",
                        s -> s.enemyAt(500)
                                .longRange(s.skill("bolt", 600, "Prob", 5_000))
                                .draws(99, 0, 5_000),
                        "walk to enemy up to " + FightScene.REACH),
                scene(
                        "a skill from a distance",
                        s -> s.enemyAt(300)
                                .longRange(s.skill("bolt", 600, "Check_Dist", 1))
                                .also("Dist_Min", 300),
                        "stop, cast bolt on enemy"),
                scene(
                        "a skill from a distance, nearer than that",
                        s -> s.enemyAt(299)
                                .longRange(s.skill("bolt", 600, "Check_Dist", 1))
                                .also("Dist_Min", 300),
                        "walk to enemy up to " + FightScene.REACH),
                scene(
                        "a skill up to a distance, farther than that",
                        s -> s.enemyAt(401)
                                .longRange(s.skill("bolt", 600, "Check_Dist", 1))
                                .also("Dist_Max", 400),
                        "walk to enemy up to " + FightScene.REACH),
                scene(
                        "a skill for a healthy enemy",
                        s -> s.enemyAt(500).enemyLife(51).longRange(s.skill("bolt", 600, "HighHP", 50)),
                        "stop, cast bolt on enemy"),
                scene(
                        "a skill for a healthy enemy, a wounded one",
                        s -> s.enemyAt(500).enemyLife(50).longRange(s.skill("bolt", 600, "HighHP", 50)),
                        "walk to enemy up to " + FightScene.REACH),
                scene(
                        "a skill for its own good health",
                        s -> s.enemyAt(500)
                                .enemyLife(1)
                                .life(51)
                                .longRange(s.skill("bolt", 600, "HighHP", 50))
                                .also("HPTarget", 1),
                        "stop, cast bolt on enemy"),
                scene(
                        "no skill without its chance",
                        s -> s.enemyAt(50).noSkillChance().longRange(s.skill("bolt", 600)),
                        "attack enemy"),
                scene(
                        "no skill without mana",
                        s -> s.enemyAt(50).mana(0).longRange(s.skill("bolt", 600)),
                        "attack enemy"),
                scene(
                        "no skill on the way",
                        s -> s.enemyAt(100).moving().longRange(s.skill("bolt", 600)),
                        "attack enemy"),
                scene(
                        "a mage casts on the way",
                        s -> s.is(AIType.MAGE).enemyAt(100).moving().longRange(s.skill("bolt", 600)),
                        "stop, cast bolt on enemy"),

                // Heals. The first number is for circling around the enemy.
                scene(
                        "heals itself in a third of the turns it has lost its life",
                        s -> s.enemyAt(50)
                                .life(10)
                                .has(AISkillScope.HEAL, s.skill("heal", 600))
                                .draws(99, 29),
                        "stop, cast heal on self"),
                scene(
                        "does not heal itself in the others",
                        s -> s.enemyAt(50)
                                .life(10)
                                .has(AISkillScope.HEAL, s.skill("heal", 600))
                                .draws(99, 30),
                        "attack enemy"),
                scene(
                        "heals its wounded leader",
                        s -> s.enemyAt(50)
                                .leaderAt(500, 50)
                                .has(AISkillScope.HEAL, s.skill("heal", 600))
                                .draws(99, 50),
                        "stop, cast heal on leader"),
                scene(
                        "walks to its wounded leader",
                        s -> s.enemyAt(50)
                                .leaderAt(900, 50)
                                .has(AISkillScope.HEAL, s.skill("heal", 600))
                                .draws(99, 50),
                        "walk to leader up to 620"),
                scene(
                        "heals of its clan only the dead",
                        s -> s.enemyAt(50)
                                .ally(true, 0)
                                .has(AISkillScope.HEAL, s.skill("heal", 600))
                                .draws(99, 99, 0),
                        "stop, cast heal on ally"),
                scene(
                        "does not heal the dead of its clan out of its reach",
                        s -> s.enemyAt(50)
                                .ally(true, 0)
                                .has(AISkillScope.HEAL, s.skill("heal", 80))
                                .draws(99, 99, 0),
                        "attack enemy"),
                scene(
                        "does not heal the wounded of its clan",
                        s -> s.enemyAt(50)
                                .ally(false, 10)
                                .has(AISkillScope.HEAL, s.skill("heal", 600))
                                .draws(99, 99, 0),
                        "attack enemy"),
                scene(
                        "heals its party in every turn",
                        s -> s.enemyAt(50).has(AISkillScope.HEAL, s.partySkill("circle")),
                        "stop, cast circle on enemy"),
                scene(
                        "leaves its leader alone in the turns beyond the life the leader has lost",
                        s -> s.enemyAt(50)
                                .leaderAt(500, 50)
                                .has(AISkillScope.HEAL, s.skill("heal", 600))
                                .draws(99, 49),
                        "attack enemy"),

                // Raising the dead.
                scene(
                        "raises its leader",
                        s -> s.enemyAt(50).leaderAt(500, 0).has(AISkillScope.RES, s.skill("raise", 600)),
                        "stop, cast raise on leader"),
                scene(
                        "raises one of its clan in a tenth of the turns",
                        s -> s.enemyAt(50)
                                .ally(true, 0)
                                .has(AISkillScope.RES, s.skill("raise", 600))
                                .draws(99, 9),
                        "stop, cast raise on ally"),

                // At the end of its life.
                scene(
                        "blows itself up below 30 percent",
                        s -> s.enemyAt(150).life(29).has(AISkillScope.SUICIDE, s.auraSkill("blast", 150)),
                        "stop, cast blast on enemy"),
                scene(
                        "a blast that is cast on the enemy waits until they touch",
                        s -> s.enemyAt(20).life(29).has(AISkillScope.SUICIDE, s.skill("blast", 900, 0)),
                        "stop, cast blast on enemy"),
                scene(
                        "a blast that is cast on the enemy, from farther away",
                        s -> s.enemyAt(500).life(29).has(AISkillScope.SUICIDE, s.skill("blast", 900, 0)),
                        "walk to enemy up to " + FightScene.REACH),
                scene(
                        "does not blow itself up at 30 percent",
                        s -> s.enemyAt(150).life(30).has(AISkillScope.SUICIDE, s.auraSkill("blast", 150)),
                        "walk to enemy up to " + FightScene.REACH),
                scene(
                        "does not blow itself up where the blast does not reach",
                        s -> s.enemyAt(151).life(29).has(AISkillScope.SUICIDE, s.auraSkill("blast", 150)),
                        "walk to enemy up to " + FightScene.REACH),

                // Rooted, or a monster that never moves. One number for all of it.
                scene("rooted within reach", s -> s.enemyAt(FightScene.REACH).rooted(), "attack enemy"),
                scene(
                        "rooted out of reach",
                        s -> s.enemyAt(FightScene.REACH + 1).rooted(),
                        ""),
                scene(
                        "rooted, it roots",
                        s -> s.enemyAt(500)
                                .rooted()
                                .has(AISkillScope.IMMOBILIZE, s.skill("root", 600))
                                .draws(14),
                        "stop, cast root on enemy"),
                scene(
                        "rooted, it seldom roots",
                        s -> s.enemyAt(500)
                                .rooted()
                                .has(AISkillScope.IMMOBILIZE, s.skill("root", 600))
                                .draws(15),
                        ""),
                scene(
                        "rooted, it curses",
                        s -> s.enemyAt(500)
                                .rooted()
                                .has(AISkillScope.DEBUFF, s.skill("curse", 600))
                                .draws(29),
                        "stop, cast curse on enemy"),
                scene(
                        "rooted, it casts what hurts in every turn",
                        s -> s.enemyAt(500).rooted().has(AISkillScope.ATTACK, s.skill("bolt", 600)),
                        "stop, cast bolt on enemy"),
                scene(
                        "rooted after a buff on itself, it casts on its enemy all the same",
                        s -> s.enemyAt(500).looksAtItself().rooted().has(AISkillScope.ATTACK, s.skill("bolt", 600)),
                        "stop, cast bolt on enemy"),
                scene(
                        "rooted, its skill reaches one body farther",
                        s -> s.enemyAt(610).rooted().has(AISkillScope.ATTACK, s.skill("bolt", 600)),
                        ""),
                scene(
                        "rooted, it hits another attacker within its reach",
                        s -> s.enemyAt(800).rooted().otherAttackerAt(FightScene.REACH - 1),
                        "attack other"),
                scene(
                        "rooted, it leaves alone who has done nothing to it",
                        s -> s.enemyAt(800).rooted().aggressiveWithBystanderAt(20),
                        ""),
                scene(
                        "rooted, it does not hit one it has forgotten",
                        s -> s.enemyAt(800).rooted().otherAttackerAt(FightScene.REACH - 1, 0),
                        ""),
                scene(
                        "rooted, it reaches neither",
                        s -> s.enemyAt(800).rooted().otherAttackerAt(FightScene.REACH + 1),
                        ""),
                scene(
                        "an enemy it may not fight, by order of its script",
                        s -> s.enemyAt(700).untouchable().ordered(),
                        "walk to enemy up to " + FightScene.REACH),
                scene(
                        "an enemy it may not fight and another attacker within its reach",
                        s -> s.enemyAt(700).untouchable().otherAttackerAt(50),
                        "attack other, turn to other"),
                scene(
                        "an enemy it may not fight and another attacker out of its reach",
                        s -> s.enemyAt(700).untouchable().otherAttackerAt(500),
                        "walk to other up to " + FightScene.REACH + ", turn to other"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("scenes")
    void thinkAttack_shouldGiveTheOrdersOfToday(String name, Consumer<FightScene> setting, String expected) {
        assertThat(ordersOf(mock(Monster.class), setting, false)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("standing")
    void thinkAttack_shouldGiveUpAnOrder_whenItCannotGetThere(
            String name, Consumer<FightScene> setting, String expected) {
        assertThat(ordersOf(mock(Monster.class), setting, 6)).endsWith(expected);
    }

    static Stream<Arguments> standing() {
        final String walk = "walk to enemy up to " + FightScene.REACH;
        return Stream.of(
                scene("it stands", s -> s.enemyAt(700).untouchable().ordered(), walk + ", forget enemy"),
                scene(
                        "behind a wall",
                        s -> s.enemyAt(700).untouchable().ordered().hidden(),
                        "walk to 700,0,0, forget enemy"),
                scene(
                        "on its way",
                        s -> s.enemyAt(700).untouchable().ordered().moving(),
                        "walk to enemy up to " + (2 * FightScene.REACH)),
                scene("it strikes", s -> s.enemyAt(50).untouchable().ordered().striking(), "attack enemy"),
                scene("one it would fight anyway", s -> s.enemyAt(700).ordered(), walk));
    }

    /** With 40 percent of its life left; the second number of the dice is the one it turns by. */
    @ParameterizedTest(name = "{0}, minions {1}, a roll of {2}: {3}")
    @CsvSource({
        "RAID_BOSS, false, 59, turn to other",
        "RAID_BOSS, false, 60, attack enemy",
        "RAID_BOSS, true, 19, turn to other",
        "RAID_BOSS, true, 20, attack enemy",
        "GRAND_BOSS, true, 9, turn to other",
        "GRAND_BOSS, true, 10, attack enemy",
        "MINION, false, 19, turn to other",
        "MINION, false, 20, attack enemy"
    })
    void thinkAttack_shouldTurnARaidToAnotherAttacker_byItsChance(
            Raid kind, boolean minions, int roll, String expected) {
        final Monster raid = mock(kind.type);
        when(raid.isRaid()).thenReturn(kind != Raid.MINION);
        when(raid.isRaidMinion()).thenReturn(kind == Raid.MINION);
        when(raid.hasMinions()).thenReturn(minions);

        assertThat(ordersOf(
                        raid, s -> s.enemyAt(50).life(40).otherAttackerAt(60).draws(99, roll, 0), false))
                .isEqualTo(expected);
    }

    @RequiredArgsConstructor
    private enum Raid {
        RAID_BOSS(RaidBoss.class),
        GRAND_BOSS(GrandBoss.class),
        MINION(Monster.class);

        private final Class<? extends Monster> type;
    }

    @ParameterizedTest(name = "in an instance: {0}")
    @ValueSource(booleans = {false, true})
    void thinkAttack_shouldGiveUp_afterTwoMinutesWithoutAHit(boolean instance) {
        final Monster monster = mock(Monster.class);
        when(monster.isInInstance()).thenReturn(instance);

        assertThat(ordersOf(monster, s -> s.enemyAt(700), true))
                .isEqualTo("calm down, forget everybody, walk" + (instance ? "" : ", back to the spawn by teleport"));
    }

    private static String ordersOf(Monster monster, Consumer<FightScene> setting, int turns) {
        return ordersOf(monster, setting, scene -> {
            final RecordingAI ai = new RecordingAI(monster, scene);
            for (int turn = 0; turn < turns; turn++) {
                ai.thinkAttack();
            }
        });
    }

    /** Who could not be attacked for a while is on its list without any hate, and a miss brings none of its own. */
    @ParameterizedTest(name = "hate before: {0}, added {1} times")
    @CsvSource({"0, 1", "5, 0"})
    void notifyActionAttacked_shouldHateWhoHasNoHateYet(long before, int added) {
        final Monster monster = mock(Monster.class);
        final FightScene scene = new FightScene(monster).enemyAt(50);

        scene.play(s -> {
            final AggroInfo known = new AggroInfo(s.enemy());
            known.addHate(before);
            when(monster.isInAggroList(s.enemy())).thenReturn(true);
            when(monster.getAggroInfo(s.enemy())).thenReturn(known);
            new RecordingAI(monster, s).notifyActionAttacked(s.enemy());
        });

        verify(monster, times(added)).addDamageHate(scene.enemy(), 0, 1);
    }

    private static String ordersOf(Monster monster, Consumer<FightScene> setting, boolean outOfPatience) {
        return ordersOf(monster, setting, scene -> think(scene, monster, outOfPatience));
    }

    private static String ordersOf(Monster monster, Consumer<FightScene> setting, Consumer<FightScene> turn) {
        when(monster.isMonster()).thenReturn(true);
        when(monster.asMonster()).thenReturn(monster);
        final FightScene scene = new FightScene(monster);
        setting.accept(scene);
        try (ChangedSetting<?> _ = ChangedSetting.of(
                        GameSettings.MONSTER, "leash.enabled=true", "leash.range=1500", "leash.restores-life=false");
                ChangedSetting<?> _ = ChangedSetting.of(
                        GameSettings.RAID_BOSS, "patience.raid-boss=0", "patience.grand-boss=0", "patience.minion=0")) {
            return String.join(", ", scene.play(turn));
        }
    }

    private static Arguments scene(String name, Consumer<FightScene> setting, String expected) {
        return Arguments.of(name, setting, expected);
    }

    private static void think(FightScene scene, Monster monster, boolean outOfPatience) {
        final RecordingAI ai = new RecordingAI(monster, scene);
        when(monster.hasAI()).thenReturn(true);
        when(monster.getAI()).thenReturn(ai);
        if (outOfPatience) {
            ReflectionTestUtils.setField(ai, "attackTimeout", -1);
        }
        scene.throwTheDice();
        ai.thinkAttack();
        if (scene.isTurnedToTheOther(ai)) {
            scene.order("turn to other");
        }
    }

    private static final class RecordingAI extends AttackableAI {
        private final FightScene scene;

        RecordingAI(Monster monster, FightScene scene) {
            super(monster);
            this.scene = scene;
        }

        @Override
        public void setIntentionActive() {
            scene.order("calm down");
        }

        @Override
        public void setIntentionMoveTo(ILocational goal) {
            scene.order("go to " + goal.getX() + "," + goal.getY() + "," + goal.getZ());
        }

        @Override
        public void moveToPawn(WorldObject pawn, int offset) {
            scene.order("walk to " + scene.nameOf(pawn) + " up to " + offset);
        }

        @Override
        protected void moveTo(int x, int y, int z) {
            scene.order("walk to " + x + "," + y + "," + z);
        }

        @Override
        public void clientStopMoving(Location place) {
            scene.order("stop");
        }
    }
}
