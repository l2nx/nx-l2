/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Keltas;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Garrisons;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class KeltasTest {
    private static final int KELTAS = 22_341;

    private final Garrisons garrisons = mock(Garrisons.class);
    private final Spawns spawns = mock(Spawns.class);

    @Test
    void keltas_shouldPostItsMen_andRetreatAfterHalfAnHour() {
        try (ScriptPlay play = play()) {
            final Attackable keltas = play.npc(KELTAS);
            play.spawn(keltas);

            verify(garrisons)
                    .post(
                            eq(keltas),
                            argThat(posts -> posts.stream()
                                                    .filter(post ->
                                                            post.returnsAfter().equals(Duration.ofSeconds(60)))
                                                    .count()
                                            == 26
                                    && posts.stream()
                                                    .filter(post ->
                                                            post.returnsAfter().equals(Duration.ofSeconds(80)))
                                                    .count()
                                            == 25));

            play.pass(Duration.ofMinutes(29));
            verify(spawns, never()).despawn(any());
            play.pass(Duration.ofMinutes(1));
            verify(spawns).despawn(keltas);
        }
    }

    @Test
    void men_shouldLeave_whenKeltasIsKilled() {
        try (ScriptPlay play = play()) {
            final Attackable keltas = play.npc(KELTAS);
            play.spawn(keltas);
            play.kill(play.player(), keltas);

            verify(garrisons).dismiss(keltas);
        }
    }

    private ScriptPlay play() {
        return new ScriptPlay(new Keltas(mock(Speech.class), garrisons, spawns, ScriptPlay.timers()));
    }
}
