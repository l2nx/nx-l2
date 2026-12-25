/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.PlainsOfLizardman;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlainsOfLizardmanTest {
    private static final int FANTASY_MUSHROOM = 18_864;
    private static final int RAINBOW_FROG = 18_866;
    private static final int SPIRIT = 18_919;
    private static final int TANTA_WARRIOR = 22_769;
    private static final int GUARD_ROLL = 1_000;
    private static final int EXPLOSION = 6_427;
    private static final int GIFT_OF_THE_FROG = 6_429;

    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Spawns spawns = mock(Spawns.class);

    @Test
    void mushroom_shouldBurstOnce_fourSecondsAfterTheFirstBlow() {
        try (ScriptPlay play = play()) {
            final Player player = play.player();
            final Attackable mushroom = play.npc(FANTASY_MUSHROOM);

            play.attack(player, mushroom, false);
            play.pass(Duration.ofSeconds(2));
            play.attack(player, mushroom, false);
            verify(death).prevent(mushroom);
            verify(death, never()).kill(any(), any());

            play.pass(Duration.ofSeconds(4));
            verify(casting, times(1)).cast(eq(mushroom), argThat(skill -> skill.getSkillId() == EXPLOSION));
            verify(death, times(1)).kill(eq(mushroom), any());
        }
    }

    @Test
    void frog_shouldDie_andASpiritBringItsGiftForSixSeconds() {
        try (ScriptPlay play = play()) {
            final Player player = play.player();
            final Attackable frog = play.npc(RAINBOW_FROG);
            final Npc spirit = play.npc(SPIRIT);
            when(spawns.spawn(eq(SPIRIT), any(), anyInt())).thenReturn(spirit);

            play.attack(player, frog, false);

            verify(death).kill(frog, player);
            verify(casting).cast(eq(spirit), eq(player), argThat(skill -> skill.getSkillId() == GIFT_OF_THE_FROG));
            play.pass(Duration.ofSeconds(5));
            verify(spawns, never()).despawn(spirit);
            play.pass(Duration.ofSeconds(1));
            verify(spawns).despawn(spirit);
        }
    }

    /** The first number is the roll for all blessings; the others are drawn for the kinds of life, of mana, of the auras, and for the best. */
    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "43, ''",
        "42 46, 6625",
        "42 45, 6626",
        "42 8, 6626",
        "42 7, 6627",
        "26 99, 6625",
        "25 99, 6625 6631",
        "12 99, 6625 6631",
        "11 99 61 7, 6625 6628 6636 6631",
        "11 99 60 6, 6625 6629 6638 6631",
        "11 99 9 4, 6625 6629 6638 6631",
        "11 99 8 3, 6625 6630 6640 6631",
        "10 99 99 99, 6625 6628 6636 6631 6674",
        "2 99 99 99, 6625 6628 6636 6631 6674",
        "1 99 99 99 34, 6625 6628 6636 6631 6674 6631 6633 6635",
        "1 99 99 99 35, 6625 6628 6636 6631 6674 6674",
        "1 99 99 99 66, 6625 6628 6636 6631 6674 6674",
        "1 99 99 99 67, 6625 6628 6636 6631 6674 6627 6630"
    })
    void lizardman_shouldLeaveBlessings_byItsRolls(String drawn, String expected) {
        final Deque<Integer> rolls = new ArrayDeque<>(
                Stream.of(drawn.split(" ")).map(Integer::valueOf).toList());
        final RandomGenerator dice = new RandomGenerator() {
            @Override
            public long nextLong() {
                return 0;
            }

            @Override
            public int nextInt(int bound) {
                return switch (bound) {
                    case 100 -> rolls.remove();
                    case GUARD_ROLL -> GUARD_ROLL - 1;
                    default -> 0;
                };
            }
        };
        try (FixedClockBinding _ = FixedClockBinding.bind(
                        new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
                ScriptPlay play = play()) {
            final Npc spirit = play.npc(SPIRIT);
            when(spawns.spawn(eq(SPIRIT), any(), anyInt())).thenReturn(spirit);

            play.kill(play.player(), TANTA_WARRIOR);

            final ArgumentCaptor<SkillHolder> blessings = ArgumentCaptor.forClass(SkillHolder.class);
            verify(casting, atLeast(0)).cast(eq(spirit), any(), blessings.capture());
            assertThat(blessings.getAllValues().stream()
                            .map(blessing -> String.valueOf(blessing.getSkillId()))
                            .collect(Collectors.joining(" ")))
                    .isEqualTo(expected);
            assertThat(rolls).isEmpty();
        }
    }

    private ScriptPlay play() {
        return new ScriptPlay(new PlainsOfLizardman(
                casting,
                death,
                mock(Movements.class),
                mock(Neighbours.class),
                mock(NpcAi.class),
                spawns,
                ScriptPlay.timers()));
    }
}
