/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.question;

import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;
import lombok.Builder;
import lombok.Singular;

/**
 * A window with "yes" and "no".
 *
 * @param asker what asks it. One question of each asker is open at a time, a newer one takes its place
 * @param time after which the window closes by itself, {@code null} for one that stays
 * @param answered gets whether it was "yes". What was true when it was asked may have changed: it checks again
 */
@Builder(toBuilder = true)
public record Question(
        Class<?> asker,
        MessageKey text,
        @Singular List<MessageParam> params,
        Duration time,
        Consumer<Boolean> answered) {
    /** In words of the server, for which the client has no text of its own. */
    public static QuestionBuilder inWords(String words) {
        return builder().text(MessageKey.S1_3).param(new MessageParam.Text(words));
    }
}
