/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.question.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.question.Question;
import java.time.Duration;

/**
 * @param number the client sends it back with the answer
 * @param time after which the window closes by itself, {@code null} for one that stays
 */
public record QuestionAsked(MessageShown text, int number, Duration time) implements ViewEvent {
    public static QuestionAsked of(Question question, int number) {
        return new QuestionAsked(new MessageShown(question.text(), question.params()), number, question.time());
    }
}
