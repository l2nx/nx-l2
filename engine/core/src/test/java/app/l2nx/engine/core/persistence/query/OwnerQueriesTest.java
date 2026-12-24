/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.TaskScheduler;

class OwnerQueriesTest {
    private static final UUID ALICE = new UUID(0, 1);
    private static final UUID BOB = new UUID(0, 2);

    private final Deque<Runnable> executor = new ArrayDeque<>();
    private final OwnerQueries queries =
            new OwnerQueries(new BackgroundQueries(this::execute, mock(TaskScheduler.class)));
    private final Deque<Runnable> loop = new ArrayDeque<>();
    private final List<String> answers = new ArrayList<>();
    private int noAnswers;
    private boolean executorIsFull;

    @Test
    void run_shouldHoldBackTheNextQueryOfOneOwnerOnly() {
        ask(ALICE, () -> "first", answers::add);
        ask(ALICE, () -> "second", answers::add);
        ask(BOB, () -> "other", answers::add);
        assertThat(executor).hasSize(2);

        runQueries();
        assertThat(answers).containsExactly("first", "other");

        runQueries();
        assertThat(answers).containsExactly("first", "other", "second");
    }

    @Test
    void run_shouldAnswerTheNextQuery_whenTheOneBeforeFails() {
        ask(
                ALICE,
                () -> {
                    throw new IllegalStateException();
                },
                answers::add);
        ask(ALICE, () -> "second", answers::add);

        runQueries();
        runQueries();

        assertThat(answers).containsExactly("second");
        assertThat(noAnswers).isEqualTo(1);
    }

    @Test
    void run_shouldAnswerTheNextQuery_whenTheOneBeforeEndsWithAnError() {
        ask(
                ALICE,
                () -> {
                    throw new StackOverflowError();
                },
                answers::add);
        ask(ALICE, () -> "second", answers::add);

        runQueries();
        runQueries();

        assertThat(answers).containsExactly("second");
        assertThat(noAnswers).isEqualTo(1);
    }

    @Test
    void run_shouldAnswerTheNextQuery_whenTheExecutorRefusesTheOneBefore() {
        executorIsFull = true;
        ask(ALICE, () -> "first", answers::add);
        ask(ALICE, () -> "second", answers::add);
        executorIsFull = false;

        runQueries();
        runQueries();

        assertThat(answers).containsExactly("second");
        assertThat(noAnswers).isEqualTo(1);
    }

    @Test
    void run_shouldAnswerTheNextQuery_whenTheAnswerOfTheOneBeforeThrows() {
        ask(ALICE, () -> "first", _ -> {
            throw new IllegalStateException();
        });
        ask(ALICE, () -> "second", answers::add);

        runQueries();
        runQueries();

        assertThat(answers).containsExactly("second");
    }

    @Test
    void run_shouldDropTheQuery_whenTooManyWait() {
        for (int i = 0; i < (OwnerQueries.MAX_WAITING + 2); i++) {
            final String answer = Integer.toString(i);
            ask(ALICE, () -> answer, answers::add);
        }
        for (int i = 0; i < (OwnerQueries.MAX_WAITING + 2); i++) {
            runQueries();
        }

        assertThat(answers).containsExactly("0", "1", "2", "3", "4", "5");
        assertThat(noAnswers).isEqualTo(1);
    }

    private void execute(Runnable query) {
        if (executorIsFull) {
            throw new RejectedExecutionException("full");
        }
        executor.add(query);
    }

    private void ask(UUID owner, Supplier<String> query, Consumer<String> onResult) {
        queries.run(owner, query, loop::add, onResult, () -> noAnswers++);
    }

    private void runQueries() {
        final List<Runnable> waiting = List.copyOf(executor);
        executor.clear();
        waiting.forEach(Runnable::run);
        while (!loop.isEmpty()) {
            try {
                loop.poll().run();
            } catch (IllegalStateException _) {
                // A loop goes on after a task that failed.
            }
        }
    }
}
