/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.combat.FakeDeaths;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.npc.AIType;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class SiegeGuardFightTest {
    private static final String ATTACK = "attack enemy";
    private static final String WALK = "walk to enemy up to " + FightScene.REACH;
    private static final String NOTHING = "";

    private final Defender guard = mock(Defender.class);

    static Stream<Arguments> scenes() {
        return Stream.of(
                scene("within its reach", s -> s.enemyAt(FightScene.REACH), ATTACK),
                scene("out of its reach", s -> s.enemyAt(FightScene.REACH + 1), WALK),
                scene("a dead enemy", s -> s.enemyAt(50).deadEnemy(), "forget enemy, calm down, walk"),
                scene("up to 1,800 from its spawn", s -> s.enemyAt(1_800), WALK),
                scene("an enemy farther from its spawn", s -> s.enemyAt(1_801), "forget enemy, go idle"),
                scene(
                        "a skill of long range",
                        s -> s.enemyAt(600).knows(s.skill("bolt", 600)),
                        "stop, cast bolt on enemy"),
                scene(
                        "a mage goes as near as its skill needs",
                        s -> s.is(AIType.MAGE).enemyAt(700).knows(s.skill("bolt", 600)),
                        "walk to enemy up to 550"),
                scene(
                        "a skill of short range in 6 turns of 100",
                        s -> s.enemyAt(50).knows(s.skill("smash", 60)).draws(5),
                        "stop, cast smash on enemy"),
                scene(
                        "no skill of short range in the others",
                        s -> s.enemyAt(50).knows(s.skill("smash", 60)).draws(6),
                        ATTACK),
                scene(
                        "an enemy out of sight, as near as it is",
                        s -> s.enemyAt(50).hidden(),
                        "walk to enemy up to 0"),
                scene(
                        "an enemy out of sight and far",
                        s -> s.enemyAt(700).hidden().knows(s.skill("bolt", 900)),
                        "walk to enemy up to 0"),
                scene(
                        "an enemy out of sight and too far from its spawn",
                        s -> s.enemyAt(1_801).hidden(),
                        "forget enemy, go idle"),
                scene(
                        "an enemy hidden below its tower",
                        s -> s.enemyAt(50).below(170).hidden(),
                        "forget enemy, go idle"),
                scene(
                        "an enemy out of sight and another one that hits it",
                        s -> s.enemyAt(700).hidden().otherAttackerAt(50),
                        "attack other"),
                scene(
                        "an enemy out of sight and one it has forgotten",
                        s -> s.enemyAt(700).hidden().otherAttackerAt(50, 0),
                        "walk to enemy up to 0"),
                scene(
                        "an enemy hidden below its tower and another one that hits it",
                        s -> s.enemyAt(50).below(170).hidden().otherAttackerAt(40),
                        "attack other"),
                scene("a healer within reach", s -> s.is(AIType.HEALER).enemyAt(50), NOTHING),
                scene(
                        "a healer whose enemy hides",
                        s -> s.is(AIType.HEALER).enemyAt(700).hidden(),
                        "forget enemy, go idle"),
                scene("a healer out of reach", s -> s.is(AIType.HEALER).enemyAt(700), NOTHING),
                scene(
                        "it never walks",
                        s -> s.enemyAt(700).like(m -> when(m.getWalkSpeed()).thenReturn(0.0)),
                        NOTHING),
                scene(
                        "it never walks and its enemy hides",
                        s -> s.enemyAt(700)
                                .hidden()
                                .like(m -> when(m.getWalkSpeed()).thenReturn(0.0)),
                        "forget enemy, go idle"),
                scene(
                        "a mercenary without a spawn",
                        s -> s.enemyAt(700).like(m -> when(m.getSpawn()).thenReturn(null)),
                        NOTHING),
                scene(
                        "muted, it walks",
                        s -> s.enemyAt(700).like(m -> when(m.isMuted()).thenReturn(true)),
                        WALK),
                scene(
                        "muted, it stays near its spawn as well",
                        s -> s.enemyAt(1_801).like(m -> when(m.isMuted()).thenReturn(true)),
                        "forget enemy, go idle"));
    }

    private static Arguments scene(String name, Consumer<FightScene> setting, String expected) {
        return Arguments.of(name, setting, expected);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("scenes")
    void thinkAttack_shouldGiveTheOrders(String name, Consumer<FightScene> setting, String expected) {
        assertThat(ordersOf(setting)).isEqualTo(expected);
    }

    @Test
    void thinkAttack_shouldSpareWhoDefends() {
        when(guard.spares(any())).thenReturn(true);

        assertThat(ordersOf(s -> s.enemyAt(50))).isEqualTo("forget enemy, go idle");
    }

    @Test
    void thinkAttack_shouldSpareTheSummonOfWhoDefends() {
        final FightScene scene = new FightScene(guard).enemyAt(50);
        final Player owner = mock(Player.class);
        final Summon summon = mock(Summon.class);
        when(summon.controller()).thenReturn(owner);
        when(summon.getName()).thenReturn("summon");
        when(summon.getTemplate()).thenReturn(mock(NpcTemplate.class));
        when(guard.spares(owner)).thenReturn(true);

        final List<String> actual = scene.play(s -> think(s, new GuardAI(guard, s), summon));

        assertThat(actual).containsExactly("forget summon", "go idle");
    }

    @ParameterizedTest(name = "has the buff already: {0}")
    @CsvSource({"false, 'stop, cast might on self'", "true, 'stop, cast bolt on enemy'"})
    void thinkAttack_shouldBuffOnlyItself(boolean buffed, String expected) {
        when(guard.isAffectedBySkill(4_030)).thenReturn(buffed);

        final String actual = ordersOf(s -> {
            final Skill might = s.skill("might", 600);
            when(might.getId()).thenReturn(4_030);
            when(might.isContinuous()).thenReturn(true);
            s.enemyAt(600).knows(might).knows(s.skill("bolt", 600));
        });

        assertThat(actual).isEqualTo(expected);
    }

    @ParameterizedTest(name = "looks {0} far, hits {1} far, somebody at {2}")
    @CsvSource({"450, 40, 450, true", "450, 40, 451, false", "450, 1100, 1100, true", "450, 1100, 1101, false"})
    void thinkActive_shouldNoticeWhomItSeesOrReaches(int looks, int hits, int distance, boolean expected) {
        final FightScene scene = new FightScene(guard).enemyAt(distance).like(m -> {
            when(m.getAggroRange()).thenReturn(looks);
            when(m.getPhysicalAttackRange()).thenReturn(hits);
            when(m.getMostHated()).thenReturn(null);
        });
        final Player player = (Player) scene.enemy();
        when(player.controller()).thenReturn(player);
        final AccessLevel access = mock(AccessLevel.class);
        when(access.canTakeAggro()).thenReturn(true);
        when(player.getAccessLevel()).thenReturn(access);

        scene.play(s -> {
            final GuardAI ai = new GuardAI(guard, s);
            ReflectionTestUtils.setField(ai, "globalAggro", 0);
            ai.intention = Intention.ACTIVE;
            ai.notifyActionThink();
        });

        verify(guard, times(expected ? 1 : 0)).addDamageHate(player, 0, 1);
    }

    @ParameterizedTest(name = "dead {0}, spared {1}, takes aggro {2}, just stood up from fake death {3}")
    @CsvSource({
        "false, false, true, false, true",
        "true, false, true, false, false",
        "false, true, true, false, false",
        "false, false, false, false, false",
        "false, false, true, true, false"
    })
    void attacksOnSight_shouldLeaveAloneWhomNobodyMayAttack(
            boolean dead, boolean spared, boolean takesAggro, boolean stoodUp, boolean expected) {
        when(guard.spares(any())).thenReturn(spared);
        final FightScene scene = new FightScene(guard).enemyAt(50);
        when(scene.enemy().isAlikeDead()).thenReturn(dead);
        final Player player = (Player) scene.enemy();
        when(player.controller()).thenReturn(player);
        final AccessLevel access = mock(AccessLevel.class);
        when(access.canTakeAggro()).thenReturn(takesAggro);
        when(player.getAccessLevel()).thenReturn(access);

        try (MockedStatic<FakeDeaths> deaths = mockStatic(FakeDeaths.class)) {
            deaths.when(() -> FakeDeaths.isSpared(player)).thenReturn(stoodUp);

            final List<String> actual =
                    scene.play(s -> s.order(String.valueOf(new GuardAI(guard, s).attacksOnSight(player))));

            assertThat(actual).containsExactly(String.valueOf(expected));
        }
    }

    private String ordersOf(Consumer<FightScene> setting) {
        final FightScene scene = new FightScene(guard);
        setting.accept(scene);
        return String.join(", ", scene.play(s -> think(s, new GuardAI(guard, s), s.enemy())));
    }

    private static void think(FightScene scene, CreatureAI ai, Creature enemy) {
        ai.setAttackTarget(enemy);
        ai.intention = Intention.ATTACK;
        scene.throwTheDice();
        ai.notifyActionThink();
    }

    private static final class GuardAI extends SiegeGuardAI {
        private final FightScene scene;

        GuardAI(Defender guard, FightScene scene) {
            super(guard);
            this.scene = scene;
        }

        @Override
        public void setIntentionActive() {
            scene.order("calm down");
        }

        @Override
        public void setIntentionIdle() {
            scene.order("go idle");
        }

        @Override
        public void moveToPawn(WorldObject pawn, int offset) {
            scene.order("walk to " + scene.nameOf(pawn) + " up to " + offset);
        }

        @Override
        public void clientStopMoving(Location place) {
            scene.order("stop");
        }
    }
}
