/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.enums.npc.AISkillScope;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.npc.MonsterSettings;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.util.ReflectionTestUtils;

/** What a monster does while it has no enemy. It drifts up to 300 from its spawn; the third number drawn is the distance. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.MONSTER")
class MonsterAtHomeTest {
    private static final int DRIFT = 300;
    private static final String NOTHING = "";

    static Stream<Arguments> scenes() {
        return Stream.of(
                scene("stands most of the time", s -> s.looksAtNobody(), NOTHING),
                scene("wanders once in 30 turns", s -> s.looksAtNobody().draws(0, 300, 500), "walk to 0,100,0"),
                scene(
                        "does not wander when it is told not to",
                        s -> s.looksAtNobody()
                                .like(m -> when(m.isRandomWalkingEnabled()).thenReturn(false))
                                .draws(0, 300, 500),
                        NOTHING),
                scene(
                        "buffs itself instead of wandering",
                        s -> s.looksAtNobody()
                                .has(AISkillScope.BUFF, s.skill("shield", 0))
                                .draws(0, 300, 500),
                        "cast shield on self"),
                scene("up to the drift from its spawn", s -> s.looksAtNobody().spawnedAt(DRIFT), NOTHING),
                scene("farther from its spawn", s -> s.looksAtNobody().spawnedAt(DRIFT + 1), "walk, return home"),
                scene(
                        "a walker away from its spawn",
                        s -> s.looksAtNobody()
                                .spawnedAt(DRIFT + 1)
                                .like(m -> when(m.isWalker()).thenReturn(true)),
                        NOTHING),
                scene(
                        "away from its spawn, forbidden to return",
                        s -> s.looksAtNobody()
                                .spawnedAt(DRIFT + 1)
                                .like(m -> when(m.canReturnToSpawnPoint()).thenReturn(false)),
                        NOTHING),
                scene("away, with somebody alive before it", s -> s.spawnedAt(DRIFT + 1), NOTHING),
                scene(
                        "away, with a dead player before it",
                        s -> s.spawnedAt(DRIFT + 1).enemyAt(20).deadEnemy(),
                        "walk, return home"),
                scene(
                        "at home it does not leave a dead player",
                        s -> s.enemyAt(20).deadEnemy().draws(0, 300, 500),
                        NOTHING),
                scene(
                        "wanders within its area",
                        s -> s.looksAtNobody().livesBetween(-50, 50).draws(0, 320, 500),
                        "walk to 20,84,0"),
                scene(
                        "the third place it thinks of is in its area",
                        s -> s.looksAtNobody().livesBetween(-50, 50).draws(0, 10, 500, 10, 500, 320, 500),
                        "walk to 20,84,0"),
                scene(
                        "none of three places is in its area",
                        s -> s.looksAtNobody().livesBetween(-50, 50).draws(0, 10, 500, 10, 500, 10, 500, 320, 500),
                        NOTHING),
                scene(
                        "on pause it stays and forgets nobody, away from its spawn with a dead player before it",
                        s -> s.spawnedAt(DRIFT + 1).enemyAt(20).deadEnemy().like(MonsterAtHomeTest::pause),
                        NOTHING),
                scene(
                        "on pause it neither wanders",
                        s -> s.looksAtNobody().like(MonsterAtHomeTest::pause).draws(0, 300, 500),
                        NOTHING),
                scene(
                        "nor follows its leader",
                        s -> s.looksAtNobody()
                                .leaderAt(201, 100)
                                .like(MonsterAtHomeTest::pause)
                                .draws(100, 200),
                        NOTHING),
                scene("outside its area", s -> s.looksAtNobody().livesBetween(1, 50), "walk, return home"),
                scene("a leader near", s -> s.looksAtNobody().leaderAt(200, 100), "walk"),
                scene(
                        "a leader who has gone on",
                        s -> s.looksAtNobody().leaderAt(201, 100).draws(100, 200),
                        "walk, walk to 131,-143,0"),
                scene(
                        "a leader who runs",
                        s -> s.looksAtNobody().leaderAt(201, 100).running().draws(100, 200),
                        "run, walk to 131,-143,0"),
                scene(
                        "the leader of a raid has more room",
                        s -> s.looksAtNobody()
                                .leaderAt(500, 100)
                                .like(m -> when(m.isRaidMinion()).thenReturn(true)),
                        "walk"),
                scene(
                        "buffs itself beside its leader",
                        s -> s.looksAtNobody()
                                .leaderAt(100, 100)
                                .has(AISkillScope.BUFF, s.skill("shield", 0))
                                .draws(0),
                        "walk, cast shield on self"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("scenes")
    void thinkActive_shouldGiveTheOrdersOfToday(String name, Consumer<FightScene> setting, String expected) {
        final Monster monster = mock(Monster.class);
        final WorldRegion region = mock(WorldRegion.class);
        when(region.areNeighborsActive()).thenReturn(true);
        when(monster.getWorldRegion()).thenReturn(region);
        when(monster.isAttackByListEmpty()).thenReturn(true);
        when(monster.canReturnToSpawnPoint()).thenReturn(true);
        when(monster.isRandomWalkingEnabled()).thenReturn(true);
        final FightScene scene = new FightScene(monster);
        setting.accept(scene);

        final ChangedSetting<MonsterSettings> drift = ChangedSetting.of(GameSettings.MONSTER, "leash.drift=" + DRIFT);
        try {
            assertThat(String.join(", ", scene.play(s -> think(s, monster)))).isEqualTo(expected);
        } finally {
            drift.close();
        }
    }

    private static void pause(Attackable monster) {
        when(monster.isCoreAIDisabled()).thenReturn(true);
    }

    private static void think(FightScene scene, Monster monster) {
        final AttackableAI ai = new AttackableAI(monster) {
            @Override
            protected void moveTo(int x, int y, int z) {
                scene.order("walk to " + x + "," + y + "," + z);
            }
        };
        // It has just appeared, and looks for no enemy.
        ReflectionTestUtils.setField(ai, "globalAggro", -10);
        ai.setTarget(monster.getTarget());
        scene.throwTheDice();
        ai.thinkActive();
    }

    private static Arguments scene(String name, Consumer<FightScene> setting, String expected) {
        return Arguments.of(name, setting, expected);
    }
}
