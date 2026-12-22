/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.enums.npc.AIType;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.Siege;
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
import org.junit.jupiter.params.provider.ValueSource;

/**
 * What the guards of a castle and of a fort do in a turn of a fight. Both classes answer the same scenes; where the two
 * answers differ, one rule for both has to choose.
 */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class SiegeGuardFightTest {
    private static final String ATTACK = "attack enemy";
    private static final String WALK = "walk to enemy up to " + FightScene.REACH;
    private static final String NOTHING = "";

    private final Defender guard = mock(Defender.class);
    private final Siege castleSiege = mock(Siege.class);
    private final FortSiege fortSiege = mock(FortSiege.class);

    static Stream<Arguments> scenes() {
        return Stream.of(
                both("within its reach", s -> s.enemyAt(FightScene.REACH), ATTACK),
                both("out of its reach", s -> s.enemyAt(FightScene.REACH + 1), WALK),
                both("a dead enemy", s -> s.enemyAt(50).deadEnemy(), "forget enemy, calm down, walk"),
                both("up to 1,800 from its spawn", s -> s.enemyAt(1_800), WALK),
                both("an enemy farther from its spawn", s -> s.enemyAt(1_801), "forget enemy, go idle"),
                both(
                        "a skill of long range",
                        s -> s.enemyAt(600).knows(s.skill("bolt", 600)),
                        "stop, cast bolt on enemy"),
                both(
                        "a mage goes as near as its skill needs",
                        s -> s.is(AIType.MAGE).enemyAt(700).knows(s.skill("bolt", 600)),
                        "walk to enemy up to 550"),
                both(
                        "a skill of short range in 6 turns of 100",
                        s -> s.enemyAt(50).knows(s.skill("smash", 60)).draws(5),
                        "stop, cast smash on enemy"),
                both(
                        "no skill of short range in the others",
                        s -> s.enemyAt(50).knows(s.skill("smash", 60)).draws(6),
                        ATTACK),
                both(
                        "an enemy out of sight, as near as it is",
                        s -> s.enemyAt(50).hidden(),
                        "walk to enemy up to 0"),
                both(
                        "an enemy out of sight and far",
                        s -> s.enemyAt(700).hidden().knows(s.skill("bolt", 900)),
                        "walk to enemy up to 0"),
                both(
                        "an enemy out of sight and too far from its spawn",
                        s -> s.enemyAt(1_801).hidden(),
                        "forget enemy, go idle"),
                both(
                        "an enemy hidden below its tower",
                        s -> s.enemyAt(50).below(170).hidden(),
                        "forget enemy, go idle"),
                both(
                        "an enemy out of sight and another one that hits it",
                        s -> s.enemyAt(700).hidden().otherAttackerAt(50),
                        "attack other"),
                both(
                        "an enemy out of sight and one it has forgotten",
                        s -> s.enemyAt(700).hidden().otherAttackerAt(50, 0),
                        "walk to enemy up to 0"),
                both(
                        "an enemy hidden below its tower and another one that hits it",
                        s -> s.enemyAt(50).below(170).hidden().otherAttackerAt(40),
                        "attack other"),

                // Where they differ.
                differ("a healer within reach", s -> s.is(AIType.HEALER).enemyAt(50), NOTHING, ATTACK),
                differ(
                        "a healer whose enemy hides",
                        s -> s.is(AIType.HEALER).enemyAt(700).hidden(),
                        "forget enemy, go idle",
                        "walk to enemy up to 0"),
                differ("a healer out of reach", s -> s.is(AIType.HEALER).enemyAt(700), NOTHING, WALK));
    }

    @ParameterizedTest(name = "castle: {0}")
    @MethodSource("scenes")
    void castleGuard_shouldGiveTheOrdersOfToday(String name, Consumer<FightScene> setting, String castle, String fort) {
        final Castle residence = mock(Castle.class);
        when(residence.getSiege()).thenReturn(castleSiege);
        when(guard.getCastle()).thenReturn(residence);

        assertThat(ordersOf(setting, true)).isEqualTo(castle);
    }

    @ParameterizedTest(name = "fort: {0}")
    @MethodSource("scenes")
    void fortGuard_shouldGiveTheOrdersOfToday(String name, Consumer<FightScene> setting, String castle, String fort) {
        final Fort residence = mock(Fort.class);
        when(residence.getSiege()).thenReturn(fortSiege);
        when(guard.getFort()).thenReturn(residence);

        assertThat(ordersOf(setting, false)).isEqualTo(fort);
    }

    @ParameterizedTest(name = "castle: {0}")
    @ValueSource(booleans = {true, false})
    void guard_shouldSpareWhoDefends(boolean castle) {
        when(castleSiege.checkIsDefender(any())).thenReturn(true);
        when(fortSiege.checkIsDefender(any())).thenReturn(true);
        final Castle ofCastle = mock(Castle.class);
        when(ofCastle.getSiege()).thenReturn(castleSiege);
        when(guard.getCastle()).thenReturn(ofCastle);
        final Fort ofFort = mock(Fort.class);
        when(ofFort.getSiege()).thenReturn(fortSiege);
        when(guard.getFort()).thenReturn(ofFort);

        assertThat(ordersOf(s -> s.enemyAt(50), castle)).isEqualTo("forget enemy, go idle");
    }

    private static Arguments both(String name, Consumer<FightScene> setting, String expected) {
        return Arguments.of(name, setting, expected, expected);
    }

    private static Arguments differ(String name, Consumer<FightScene> setting, String castle, String fort) {
        return Arguments.of(name, setting, castle, fort);
    }

    private String ordersOf(Consumer<FightScene> setting, boolean castle) {
        final FightScene scene = new FightScene(guard);
        setting.accept(scene);
        return String.join(
                ", ", scene.play(s -> think(s, castle ? new CastleGuardAI(guard, s) : new FortGuardAI(guard, s))));
    }

    private static void think(FightScene scene, CreatureAI ai) {
        ai.setAttackTarget(scene.enemy());
        ai.intention = Intention.ATTACK;
        scene.throwTheDice();
        ai.notifyActionThink();
    }

    private static final class CastleGuardAI extends SiegeGuardAI {
        private final FightScene scene;

        CastleGuardAI(Defender guard, FightScene scene) {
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

    private static final class FortGuardAI extends FortSiegeGuardAI {
        private final FightScene scene;

        FortGuardAI(Defender guard, FightScene scene) {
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
