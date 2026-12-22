/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.question;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.question.view.QuestionAsked;
import java.util.ArrayList;
import java.util.List;

/** What a player is asked. An answer counts once, in time, and only for the very question it was given to. */
public final class Questions {
    private static final ComponentKey<OpenQuestions> OPEN_QUESTIONS = ComponentKey.of(OpenQuestions.class);
    /** An answer on its way when the window closes still counts. */
    private static final long LATE_ANSWER_MILLIS = 5_000;

    private Questions() {}

    /** Takes the place of an open one of the same asker; those of others stay open beside it. */
    public static void ask(Player player, Question question) {
        final OpenQuestions questions = questionsTo(player);
        questions.open.removeIf(asked -> asked.isOver() || asked.isOf(question.asker()));
        final long until = question.time() == null
                ? Long.MAX_VALUE
                : ClockBridge.gameMillis() + question.time().toMillis() + LATE_ANSWER_MILLIS;
        final Asked asked = new Asked(++questions.lastNumber, question, until);
        questions.open.add(asked);
        player.tell(QuestionAsked.of(question, asked.number()));
    }

    /** @param number the client sends back with the answer what came with the question */
    public static void answer(Player player, int number, boolean yes) {
        final OpenQuestions questions = OPEN_QUESTIONS.get(player);
        if (questions == null) {
            return;
        }
        for (Asked asked : questions.open) {
            if (asked.number() == number) {
                // Before the answer runs: it may ask the next question.
                questions.open.remove(asked);
                if (!asked.isOver()) {
                    asked.question().answered().accept(yes);
                }
                return;
            }
        }
    }

    public static boolean isOpen(Player player, Class<?> asker) {
        final OpenQuestions questions = OPEN_QUESTIONS.get(player);
        return (questions != null) && questions.open.stream().anyMatch(asked -> asked.isOf(asker) && !asked.isOver());
    }

    /** An answer to it does nothing any more. */
    public static void withdraw(Player player, Class<?> asker) {
        final OpenQuestions questions = OPEN_QUESTIONS.get(player);
        if (questions != null) {
            questions.open.removeIf(asked -> asked.isOf(asker));
        }
    }

    private static OpenQuestions questionsTo(Player player) {
        final OpenQuestions questions = OPEN_QUESTIONS.get(player);
        if (questions != null) {
            return questions;
        }
        final OpenQuestions first = new OpenQuestions();
        OPEN_QUESTIONS.attach(player, first);
        return first;
    }

    private static final class OpenQuestions {
        private final List<Asked> open = new ArrayList<>(1);
        private int lastNumber;
    }

    private record Asked(int number, Question question, long until) {
        private boolean isOf(Class<?> asker) {
            return question.asker() == asker;
        }

        private boolean isOver() {
            return ClockBridge.gameMillis() > until;
        }
    }
}
