/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.FantasyIsle.Parade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ParadeTest {
    private static final int STRETCHES = 5;
    private static final int ROWS_IN_SEVEN_MINUTES = 84;
    /** What is left of the hour after the seven minutes. */
    private static final Duration UNTIL_THE_NEXT_PARADE = Duration.ofMinutes(53);
    /** The clock of the test begins at midnight of the game. */
    private static final Duration UNTIL_EIGHT_IN_THE_MORNING = Duration.ofMinutes(80);

    private final Movements movements = mock(Movements.class);
    private final Spawns spawns = mock(Spawns.class);
    private final List<Npc> artists = new ArrayList<>();

    @Test
    void artists_shouldWalkToTheirGoal_andLeaveThere() {
        try (ScriptPlay play = new ScriptPlay(new Parade(movements, spawns, ScriptPlay.timers()))) {
            when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
                final Npc artist = play.npc(call.getArgument(0));
                Lives.begin(artist);
                when(artist.calculateDistance2D(any())).thenReturn(1_000.0);
                when(artist.isMoving()).thenReturn(true);
                artists.add(artist);
                return artist;
            });
            doAnswer(call -> {
                        Lives.end(call.<Npc>getArgument(0));
                        return null;
                    })
                    .when(spawns)
                    .despawn(any());
            play.start();
            play.pass(UNTIL_EIGHT_IN_THE_MORNING);
            play.pass(Duration.ofMillis(1));
            assertThat(artists).as("two at the sides, on each stretch").hasSize(2 * STRETCHES);

            final Npc first = artists.getFirst();
            verify(movements).runTo(eq(first), any());
            when(first.isMoving()).thenReturn(false);
            play.pass(Duration.ofSeconds(1));
            verify(movements).moveTo(eq(first), any());

            when(first.calculateDistance2D(any())).thenReturn(99.0);
            play.pass(Duration.ofSeconds(1));
            verify(spawns).despawn(first);

            for (int row = 0; row < ROWS_IN_SEVEN_MINUTES; row++) {
                play.pass(Duration.ofSeconds(5));
            }
            artists.forEach(artist -> verify(spawns).despawn(artist));

            artists.clear();
            play.pass(UNTIL_THE_NEXT_PARADE);
            play.pass(Duration.ofMillis(1));
            assertThat(artists).as("six hours of the game later the next one").hasSize(2 * STRETCHES);
        }
    }
}
