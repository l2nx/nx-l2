/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.Beleth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Approach;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Cast;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BelethSkillsTest {
    private static final SkillHolder BLEED = new SkillHolder(5_495, 1);
    private static final SkillHolder FIREBALL = new SkillHolder(5_496, 1);
    private static final SkillHolder HORN = new SkillHolder(5_497, 1);
    private static final SkillHolder LIGHTENING = new SkillHolder(5_499, 1);
    /** So many that each chance falls both ways. */
    private static final int TIMES = 400;

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Neighbours neighbours = mock(Neighbours.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Attackable beleth = mock(Attackable.class);
    private final Player player = mock(Player.class);
    private BelethSkills skills;

    @BeforeEach
    void setUp() {
        skills = new BelethSkills(ScriptPlay.timers(), neighbours, movements, ai, casting);
        WorldLoopExtension.runInPass(() -> {
            Lives.begin(beleth);
            Lives.begin(player);
        });
    }

    private void someoneStandsWithin(int radius) {
        when(neighbours.anyPlayer(eq(beleth), anyInt()))
                .thenAnswer(call -> call.<Integer>getArgument(1) >= radius ? player : null);
    }

    private static void often(Runnable what) {
        WorldLoopExtension.runInPass(() -> {
            for (int i = 0; i < TIMES; i++) {
                what.run();
            }
        });
    }

    private long casts() {
        return mockingDetails(casting).getInvocations().size();
    }

    @Test
    void newcomer_shouldBleedWhoStandsNear_sixTimesInTen() {
        often(() -> skills.appear(beleth));
        verify(casting, never()).cast(any(), any());
        verify(movements, atLeastOnce()).run(beleth);

        someoneStandsWithin(300);
        often(() -> skills.appear(beleth));

        verify(casting, atLeastOnce()).cast(beleth, BLEED);
        assertThat(casts()).isBetween(TIMES * 5L / 10, TIMES * 7L / 10);
    }

    @Test
    void newcomer_shouldBleedNobody_ofAScene() {
        someoneStandsWithin(100);
        when(beleth.isCoreAIDisabled()).thenReturn(true);

        often(() -> skills.appear(beleth));

        verifyNoInteractions(casting);
    }

    @Test
    void approach_shouldMakeHimBleedThem_fourTimesInTen() {
        someoneStandsWithin(200);

        often(() -> skills.meet(new Approach(player, beleth, false)));

        verify(casting, atLeastOnce()).cast(beleth, BLEED);
        assertThat(casts()).isBetween(TIMES * 3L / 10, TIMES * 5L / 10);
    }

    /** From afar no blow is answered by lightening, and those who are too far from the attacker do nothing. */
    @Test
    void blowFromAfar_shouldBringTheFireOfAllWhoReachTheAttacker() {
        final Attackable another = mock(Attackable.class);
        final Attackable tooFar = mock(Attackable.class);
        final Attackable busy = mock(Attackable.class);
        when(player.getX()).thenReturn(600);
        when(another.getX()).thenReturn(1_500);
        when(tooFar.getX()).thenReturn(1_501);
        when(busy.isCastingNow()).thenReturn(true);
        final Attackable fallen = mock(Attackable.class);
        when(fallen.isDead()).thenReturn(true);

        often(() -> skills.answer(hit(), List.of(beleth, another, tooFar, busy, fallen)));

        verify(casting, atLeastOnce()).cast(beleth, player, FIREBALL);
        verify(casting, atLeastOnce()).cast(another, player, FIREBALL);
        verify(casting, never()).cast(eq(tooFar), any(), any());
        verify(casting, never()).cast(eq(busy), any(), any());
        verify(casting, never()).cast(eq(fallen), any(), any());
        verify(casting, never()).cast(any(), any());
        assertThat(casts()).isBetween(2 * TIMES * 5L / 10, 2 * TIMES * 7L / 10);
    }

    @Test
    void blowFromNear_shouldNowAndThenBringLightening_orBeForgotten() {
        someoneStandsWithin(200);
        often(() -> skills.answer(hit(), List.of(beleth)));
        verify(casting, atLeastOnce()).cast(beleth, LIGHTENING);
        verify(casting, atLeastOnce()).cast(beleth, player, FIREBALL);
        verify(ai, never()).forgetHate(any());

        clearInvocations(casting);
        someoneStandsWithin(201);
        often(() -> skills.answer(hit(), List.of(beleth)));

        verify(casting, never()).cast(any(), any());
        verify(ai, atLeastOnce()).forgetHate(beleth);
    }

    private Attack hit() {
        return new Attack(player, beleth, 1, null, false);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void heal_shouldBeAnsweredByTheHorn_eightTimesInTen(boolean heals) {
        final Skill skill = mock(Skill.class);
        when(skill.hasEffectType(EffectType.HEAL)).thenReturn(heals);

        often(() -> skills.punishAHeal(new SkillSeen(beleth, player, skill, List.of(), false)));

        if (heals) {
            verify(casting, atLeastOnce()).cast(beleth, player, HORN);
            assertThat(casts()).isBetween(TIMES * 7L / 10, TIMES * 9L / 10);
        } else {
            verifyNoInteractions(casting);
        }
    }

    @Test
    void afterACast_shouldBurnTheSameOne_orRunAfterThemFirst() {
        when(beleth.calculateDistance2D(player)).thenReturn(890.0);
        goOn(player);
        verify(casting).cast(beleth, player, FIREBALL);
        verify(movements, never()).follow(any(), any());

        clearInvocations(casting);
        when(beleth.calculateDistance2D(player)).thenReturn(1_050.0);
        when(beleth.isRunning()).thenReturn(true);
        when(beleth.getRunSpeed()).thenReturn(160.0);
        goOn(player);
        verify(movements).follow(beleth, player);
        WorldLoopExtension.passAfter(Duration.ofMillis(950));
        verifyNoInteractions(casting);
        WorldLoopExtension.passAfter(Duration.ofMillis(50));

        verify(casting).cast(beleth, player, FIREBALL);
    }

    @Test
    void afterACast_shouldStay_whenHeCannotMove() {
        when(beleth.calculateDistance2D(player)).thenReturn(1_050.0);
        when(beleth.isMovementDisabled()).thenReturn(true);

        goOn(player);

        verifyNoInteractions(casting, movements);
    }

    @Test
    void afterACastAtOneWhoIsDead_shouldChooseAnother() {
        final Player fallen = mock(Player.class);
        when(fallen.isDead()).thenReturn(true);
        someoneStandsWithin(950);
        often(() -> skills.goOn(new Cast(beleth, null, fallen)));
        verify(casting, atLeastOnce()).cast(beleth, player, FIREBALL);
        verify(casting, never()).cast(any(), any());
        verify(ai, never()).forgetHate(any());

        someoneStandsWithin(951);
        goOn(null);
        verify(ai).forgetHate(beleth);

        someoneStandsWithin(200);
        often(() -> skills.goOn(new Cast(beleth, null, fallen)));
        verify(casting, atLeastOnce()).cast(beleth, LIGHTENING);
    }

    private void goOn(Player target) {
        WorldLoopExtension.runInPass(() -> skills.goOn(new Cast(beleth, null, target)));
    }
}
