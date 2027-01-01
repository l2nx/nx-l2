/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.message.view.MovieStarted;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SceneMovieTest {
    @Test
    void movie_shouldStartInTurns_whileAnotherCrowdMoves() {
        final List<Player> watchers = players(10);

        try (BusyMassWork anotherCrowd = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> new Scenes().forPlayers(watchers).movie(Movie.SC_LINDVIOR));
            for (Player watcher : watchers) {
                verify(watcher, never()).tell(any(MovieStarted.class));
            }

            anotherCrowd.end();
        }

        for (Player watcher : watchers) {
            verify(watcher).tell(new MovieStarted(Movie.SC_LINDVIOR.getClientId()));
        }
    }

    /** A script that shows one film after another asks whether the first is still seen. */
    @Test
    void movie_shouldStartAtOnceForAParty_whileAnotherCrowdMoves() {
        final List<Player> party = players(9);

        try (BusyMassWork _ = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> new Scenes().forPlayers(party).movie(Movie.SC_LINDVIOR));

            for (Player watcher : party) {
                verify(watcher).tell(new MovieStarted(Movie.SC_LINDVIOR.getClientId()));
            }
        }
    }

    private static List<Player> players(int number) {
        return Stream.generate(() -> mock(Player.class)).limit(number).toList();
    }
}
