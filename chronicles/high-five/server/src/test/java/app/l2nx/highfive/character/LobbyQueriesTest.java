/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.query.EntryQueries;
import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.character.view.ServerClosed;
import app.l2nx.highfive.managers.DailyResetManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LobbyQueriesTest {
    private static final Duration SECOND = Duration.ofSeconds(1);

    /** What the threads of the lobby have not done yet. */
    private final Queue<Runnable> queue = new ArrayDeque<>();

    private final LobbyQueries lobby = new LobbyQueries(EntryQueries.on(queue::add), mock(AggregateWriter.class));
    private final List<GameClient> answered = new ArrayList<>();

    @BeforeEach
    void install() {
        WorldLoopExtension.runInPass(() -> lobby.install(WorldPartition.loop()));
    }

    private static GameClient client() {
        final GameClient client = mock(GameClient.class);
        final Session session = mock(Session.class);
        when(client.session()).thenReturn(session);
        when(client.port()).thenReturn(mock(ClientPort.class));
        doAnswer(_ -> when(session.currentHold()).thenReturn(1)).when(session).hold();
        return client;
    }

    private GameClient enters() {
        final GameClient client = client();
        WorldLoopExtension.runInPass(() -> {
            lobby.await(client);
            lobby.run(client, () -> client, answered::add, _ -> {});
        });
        return client;
    }

    private void passSeconds(int seconds) {
        for (int i = 0; i < seconds; i++) {
            WorldLoopExtension.passAfter(SECOND);
        }
    }

    private static void assertDisconnected(GameClient client, boolean disconnected) {
        if (disconnected) {
            verify(client.port()).emitAndClose(ServerClosed.INSTANCE);
        } else {
            verify(client.port(), never()).emitAndClose(any());
        }
    }

    @Test
    void run_shouldDisconnectNobody_whenThousandsComeAtOnceAndTheDatabaseAnswers() {
        final List<GameClient> clients =
                IntStream.range(0, 2_000).mapToObj(_ -> enters()).toList();

        // Forty times the limit until the last one has its turn.
        while (!queue.isEmpty()) {
            for (int i = 0; i < 5 && !queue.isEmpty(); i++) {
                queue.remove().run();
            }
            WorldLoopExtension.passAfter(SECOND);
        }

        assertThat(answered).hasSize(clients.size());
        clients.forEach(client -> assertDisconnected(client, false));
    }

    @Test
    void run_shouldDisconnectWhoWaits_whenTheDatabaseHasAnsweredNobodyForTheLimit() {
        final GameClient served = enters();
        final GameClient first = enters();
        final GameClient second = enters();
        passSeconds(8);
        queue.remove().run();

        passSeconds(9);
        assertDisconnected(first, false);
        passSeconds(3);

        assertThat(answered).containsExactly(served);
        assertDisconnected(served, false);
        assertDisconnected(first, true);
        assertDisconnected(second, true);
    }

    @Test
    void await_shouldDisconnectWhoWaitsForItsLastExit_thoughOthersAreAnswered() {
        final GameClient back = client();
        WorldLoopExtension.runInPass(() -> lobby.await(back));

        for (int i = 0; i < 12; i++) {
            enters();
            queue.remove().run();
            passSeconds(1);
        }

        assertDisconnected(back, true);
        assertThat(answered).hasSize(12);
    }

    @Test
    void await_shouldDisconnectNobody_whileTheDailyResetRuns() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.inFlightAggregates().tryBegin(DailyResetManager.OFFLINE_RESET_ID));
        final GameClient client = client();
        WorldLoopExtension.runInPass(() -> lobby.await(client));

        passSeconds(60);
        assertDisconnected(client, false);

        WorldLoopExtension.runInPass(() -> WorldPartition.inFlightAggregates().end(DailyResetManager.OFFLINE_RESET_ID));
        passSeconds(12);
        assertDisconnected(client, true);
    }

    @Test
    void await_shouldLeaveOutWhatPassesBefore() {
        final GameClient fighter = client();
        WorldLoopExtension.runInPass(() -> lobby.await(fighter, Duration.ofSeconds(15)));

        passSeconds(23);
        assertDisconnected(fighter, false);
        passSeconds(4);

        assertDisconnected(fighter, true);
    }

    @Test
    void await_shouldLeaveOutWhatPassesBefore_alsoWhenTheDailyResetRunsMeanwhile() {
        final GameClient fighter = client();
        WorldLoopExtension.runInPass(() -> {
            WorldPartition.inFlightAggregates().tryBegin(DailyResetManager.OFFLINE_RESET_ID);
            lobby.await(fighter, Duration.ofSeconds(15));
        });
        passSeconds(1);
        WorldLoopExtension.runInPass(() -> WorldPartition.inFlightAggregates().end(DailyResetManager.OFFLINE_RESET_ID));

        passSeconds(22);
        assertDisconnected(fighter, false);
        passSeconds(4);

        assertDisconnected(fighter, true);
    }

    @Test
    void await_shouldNotDisconnectWhomSomebodyElseHoldsMeanwhile() {
        final GameClient client = client();
        WorldLoopExtension.runInPass(() -> lobby.await(client));
        when(client.session().currentHold()).thenReturn(2);

        passSeconds(15);

        assertDisconnected(client, false);
    }

    @Test
    void await_shouldForgetWhoHasItsSessionBack() {
        final GameClient client = client();
        WorldLoopExtension.runInPass(() -> lobby.await(client));
        when(client.session().currentHold()).thenReturn(0);

        passSeconds(15);

        assertDisconnected(client, false);
    }
}
