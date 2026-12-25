/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.DenOfEvil;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FrightenedRagnaOrcTest {
    private static final int ORC = 18_807;
    private static final int REWARD_ROLL = 100_000;

    private final Speech speech = mock(Speech.class);
    private final Casting casting = mock(Casting.class);
    private final Drops drops = mock(Drops.class);
    private final Spawns spawns = mock(Spawns.class);

    @ParameterizedTest(name = "rolls {0} and {1}: ten piles of {2}")
    @CsvSource({"9, 0, 1000000", "10, 999, 10000", "10, 1000, 0"})
    void orc_shouldPayWhoeverLetItLive_byTwoRolls(int first, int second, long pile) {
        final Deque<Integer> rolls = new ArrayDeque<>(List.of(first, second));
        final RandomGenerator dice = new RandomGenerator() {
            @Override
            public long nextLong() {
                return 0;
            }

            @Override
            public int nextInt(int bound) {
                return bound == REWARD_ROLL ? rolls.remove() : 0;
            }
        };
        try (FixedClockBinding _ = FixedClockBinding.bind(
                        new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
                ScriptPlay play = play()) {
            final Player player = play.player();
            final Attackable orc = play.npc(ORC);
            begs(play, player, orc);
            play.pass(Duration.ofSeconds(10));

            verify(drops, times(pile == 0 ? 0 : 10)).drop(orc, player, Inventory.ADENA_ID, pile);
            verify(drops, times(pile == 0 ? 0 : 10)).drop(any(), any(), anyInt(), anyLong());
            verify(spawns, never()).despawn(any());

            play.pass(Duration.ofSeconds(1));
            verify(spawns).despawn(orc);
        }
    }

    @Test
    void orc_shouldPayNobody_whenItIsKilledWhileItBegs() {
        try (ScriptPlay play = play()) {
            final Player player = play.player();
            final Attackable orc = play.npc(ORC);
            begs(play, player, orc);
            when(orc.isDead()).thenReturn(true);
            play.pass(Duration.ofSeconds(20));

            verifyNoInteractions(drops, spawns);
        }
    }

    /** The blow that kills has gone past the part of its health at which it begs. */
    @Test
    void orc_shouldBeSilent_whenTheBlowKillsIt() {
        try (ScriptPlay play = play()) {
            final Attackable orc = play.npc(ORC);
            when(orc.getMaxHp()).thenReturn(100);
            when(orc.isDead()).thenReturn(true);
            play.attack(play.player(), orc, false);
            play.attack(play.player(), orc, false);

            verify(speech, never()).say(eq(orc), any());
        }
    }

    private static void begs(ScriptPlay play, Player player, Attackable orc) {
        when(orc.getMaxHp()).thenReturn(100);
        when(orc.getCurrentHp()).thenReturn(10.0);
        play.attack(player, orc, false);
        play.attack(player, orc, false);
    }

    private ScriptPlay play() {
        return new ScriptPlay(new FrightenedRagnaOrc(speech, casting, drops, spawns, ScriptPlay.timers()));
    }
}
