/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class OwnerQueriesTest {
    private static final UUID ALICE = new UUID(0, 1);
    private static final UUID BOB = new UUID(0, 2);

    private final Deque<Runnable> executor = new ArrayDeque<>();
    private final OwnerQueries queries =
            new OwnerQueries(new BackgroundQueries(executor::add, mock(TaskScheduler.class)));
    private final Player alice = mock(Player.class);
    private final List<String> answers = new ArrayList<>();

    @Test
    void run_shouldHoldBackTheNextQueryOfOneOwnerOnly() {
        WorldLoopExtension.runInPass(() -> {
            queries.run(alice, ALICE, () -> "first", answers::add);
            queries.run(alice, ALICE, () -> "second", answers::add);
            queries.run(alice, BOB, () -> "other", answers::add);
        });
        assertThat(executor).hasSize(2);

        runQueries();
        assertThat(answers).containsExactly("first", "other");

        runQueries();
        assertThat(answers).containsExactly("first", "other", "second");
    }

    @Test
    void run_shouldAnswerTheNextQuery_whenTheOneBeforeFails() {
        WorldLoopExtension.runInPass(() -> {
            queries.<String>run(
                    alice,
                    ALICE,
                    () -> {
                        throw new IllegalStateException();
                    },
                    answers::add);
            queries.run(alice, ALICE, () -> "second", answers::add);
        });

        runQueries();
        runQueries();

        assertThat(answers).containsExactly("second");
        verify(alice).tell(ServerText.BOARD_DOES_NOT_ANSWER);
    }

    @Test
    void run_shouldAnswerTheNextQuery_whenTheAnswerOfTheOneBeforeThrows() {
        WorldLoopExtension.runInPass(() -> {
            queries.run(alice, ALICE, () -> "first", _ -> {
                throw new IllegalStateException();
            });
            queries.run(alice, ALICE, () -> "second", answers::add);
        });

        runQueries();
        runQueries();

        assertThat(answers).containsExactly("second");
    }

    @Test
    void run_shouldDropTheQuery_whenTooManyWait() {
        WorldLoopExtension.runInPass(() -> {
            for (int i = 0; i < (OwnerQueries.MAX_WAITING + 2); i++) {
                final String answer = Integer.toString(i);
                queries.run(alice, ALICE, () -> answer, answers::add);
            }
        });
        for (int i = 0; i < (OwnerQueries.MAX_WAITING + 2); i++) {
            runQueries();
        }

        assertThat(answers).containsExactly("0", "1", "2", "3", "4", "5");
        verify(alice).tell(ServerText.BOARD_DOES_NOT_ANSWER);
    }

    private void runQueries() {
        final List<Runnable> waiting = List.copyOf(executor);
        executor.clear();
        waiting.forEach(Runnable::run);
        WorldLoopExtension.passAfter(Duration.ZERO);
    }
}
