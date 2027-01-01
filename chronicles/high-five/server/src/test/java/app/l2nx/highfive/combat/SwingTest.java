/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyByte;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.combat.view.AttackStarted.Blow;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.stat.CreatureStat;
import app.l2nx.highfive.entity.actor.stat.NpcStat;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.world.combat.Hostility;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SwingTest {
    private final Creature attacker = mock(Creature.class);
    private final Creature target = monster(1);
    private int looks;

    @BeforeEach
    void aPole() {
        final NpcStat stat = mock(NpcStat.class);
        when(stat.getPhysicalAttackAngle()).thenReturn(360);
        when(stat.getPhysicalAttackRange()).thenReturn(80);
        when(attacker.getStat()).thenReturn(stat);
    }

    @Test
    void strikeTwice_shouldHitNobody_whenBothBlowsMiss() {
        final Swing swing = swing(true, made -> made.strikeTwice(1_000));

        assertThat(swing.hits()).isFalse();
        assertThat(swing.shown().blows()).hasSize(2).allMatch(Blow::missed).allMatch(blow -> blow.damage() == 0);
    }

    @Test
    void strikeTwice_shouldHalveTheDamage() {
        final Swing swing = swing(false, made -> made.strikeTwice(1_000));

        assertThat(swing.hits()).isTrue();
        assertThat(swing.shown().blows()).extracting(Blow::damage).containsExactly(50, 50);
    }

    @Test
    void strikeAround_shouldHurtEachFurtherEnemyLess_upToTheLimitBesideTheTarget() {
        when(attacker.calcStat(Stat.ATTACK_COUNT_MAX, 1, null, null)).thenReturn(3.0);

        final Swing swing = swing(false, made -> made.strikeAround(1_000));

        assertThat(swing.shown().blows()).extracting(Blow::targetHandle).containsExactly(1, 2, 3, 4);
        assertThat(swing.shown().blows()).extracting(Blow::damage).containsExactly(100, 85, 73, 64);
    }

    @Test
    void strikeAround_shouldPassOverWhomTheAttackerDoesNotSee_andCountOnlyTheStruck() {
        when(attacker.calcStat(Stat.ATTACK_COUNT_MAX, 1, null, null)).thenReturn(2.0);
        final Creature hidden = monster(2);

        final Swing swing = swing(
                attacker,
                List.of(target, hidden, monster(3), monster(4)),
                List.of(hidden),
                false,
                made -> made.strikeAround(1_000));

        assertThat(swing.shown().blows()).extracting(Blow::targetHandle).containsExactly(1, 3, 4);
        assertThat(swing.shown().blows()).extracting(Blow::damage).containsExactly(100, 85, 73);
    }

    @ParameterizedTest(name = "{0} out of sight before one in sight: {1} looks, {2} blows")
    @CsvSource({"19, 20, 2", "20, 20, 1", "100, 20, 1"})
    void strikeAround_shouldEnd_whenItHasLookedAtTwentyEnemiesOutOfSight(int outOfSight, int expected, int blows) {
        when(attacker.calcStat(Stat.ATTACK_COUNT_MAX, 1, null, null)).thenReturn(3.0);
        final List<Creature> hidden =
                IntStream.range(0, outOfSight).mapToObj(i -> monster(100 + i)).toList();
        final List<Creature> around = new ArrayList<>(hidden);
        around.add(monster(2));

        final Swing swing = swing(attacker, around, hidden, false, made -> made.strikeAround(1_000));

        assertThat(looks).isEqualTo(expected);
        assertThat(swing.shown().blows()).hasSize(blows);
    }

    @ParameterizedTest(name = "looks to {0}, the enemy stands to {1}, an angle of 120: struck {2}")
    @CsvSource({
        "0, 100, true",
        "0, 140, false",
        "350, 10, true",
        "10, 350, true",
        "350, 100, true",
        "350, 120, false",
        "10, 260, true",
        "10, 240, false",
        "90, 270, false"
    })
    void strikeAround_shouldStrikeOnBothSidesOfTheFront(int look, int direction, boolean struck) {
        when(attacker.getStat().getPhysicalAttackAngle()).thenReturn(120);
        when(attacker.calcStat(Stat.ATTACK_COUNT_MAX, 1, null, null)).thenReturn(5.0);
        when(attacker.getHeading()).thenReturn((int) (look * (65_536 / 360.0)));
        final Creature beside = monster(2);
        when(attacker.calculateDirectionTo(beside)).thenReturn((double) direction);

        final Swing swing = swing(attacker, List.of(target, beside), false, made -> made.strikeAround(1_000));

        assertThat(swing.shown().blows()).hasSize(struck ? 2 : 1);
    }

    @ParameterizedTest(name = "chaos {0}, attacks a monster {1}: {2} of 1 player and 1 monster beside")
    @CsvSource({"false, false, 1", "true, false, 2", "false, true, 0", "true, true, 1"})
    void strikeAround_shouldSpareWhomAMonsterDoesNotFight(boolean chaos, boolean attacksAMonster, int struck) {
        final Monster pole = mock(Monster.class);
        final CreatureStat stat = attacker.getStat();
        doReturn(stat).when(pole).getStat();
        when(pole.isAttackable()).thenReturn(true);
        when(pole.asAttackable()).thenReturn(pole);
        when(pole.isChaos()).thenReturn(chaos);
        when(pole.calcStat(Stat.ATTACK_COUNT_MAX, 1, null, null)).thenReturn(5.0);
        when(target.isAttackable()).thenReturn(attacksAMonster);
        final Creature player = mock(Player.class);
        when(player.isPlayer()).thenReturn(true);
        final Creature monster = monster(3);
        when(monster.isAttackable()).thenReturn(true);

        final Swing swing = swing(pole, List.of(target, player, monster), false, made -> made.strikeAround(1_000));

        assertThat(swing.shown().blows()).hasSize(1 + struck);
    }

    private Swing swing(boolean misses, Consumer<Swing> strike) {
        return swing(attacker, List.of(target, monster(2), monster(3), monster(4), monster(5)), misses, strike);
    }

    private Swing swing(Creature attacker, List<Creature> around, boolean misses, Consumer<Swing> strike) {
        return swing(attacker, around, List.of(), misses, strike);
    }

    private Swing swing(
            Creature attacker, List<Creature> around, List<Creature> hidden, boolean misses, Consumer<Swing> strike) {
        final Swing swing = new Swing(attacker, target, null);
        try (MockedStatic<Formulas> formulas = mockStatic(Formulas.class);
                MockedStatic<World> world = mockStatic(World.class);
                MockedStatic<Hostility> hostility = mockStatic(Hostility.class);
                MockedStatic<Geo> geo = mockStatic(Geo.class)) {
            formulas.when(() -> Formulas.calcHitMiss(any(), any())).thenReturn(misses);
            formulas.when(() -> Formulas.calcPhysDam(any(), any(), any(), anyByte(), anyBoolean(), anyBoolean()))
                    .thenReturn(100.0);
            world.when(() -> World.getVisibleObjectsInRange(attacker, Damageable.class, 80))
                    .thenReturn(List.copyOf(around));
            hostility.when(() -> Hostility.attacksOnClick(any(), any())).thenReturn(true);
            geo.when(() -> Geo.canSee(eq(attacker), any(WorldObject.class))).thenAnswer(call -> {
                looks++;
                return !hidden.contains(call.<Creature>getArgument(1));
            });
            WorldLoopExtension.runInPass(() -> strike.accept(swing));
        }
        return swing;
    }

    private static Creature monster(int handle) {
        final Creature monster = mock(Monster.class);
        when(monster.getObjectId()).thenReturn(handle);
        return monster;
    }
}
