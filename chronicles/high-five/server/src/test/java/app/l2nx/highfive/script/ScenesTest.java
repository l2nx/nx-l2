/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.message.view.MovieStarted;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ScenesTest {
    @Test
    void movie_shouldBeSeenByAll() {
        final List<Player> audience = List.of(mock(Player.class), mock(Player.class));

        WorldLoopExtension.runInPass(() -> new Scenes().forPlayers(audience).movie(Movie.SC_BOSS_FREYA_FORCED_DEFEAT));

        for (Player player : audience) {
            verify(player).tell(new MovieStarted(Movie.SC_BOSS_FREYA_FORCED_DEFEAT.getClientId()));
        }
    }
}
