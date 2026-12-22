/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.question.command.AnswerQuestion;
import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public final class QuestionDecoders {
    private static final int YES = 1;

    private QuestionDecoders() {}

    /** The id of the text, the answer, the number of the question. */
    public static Object answer(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("DlgAnswer", frame, in -> {
            in.skipBytes(Integer.BYTES);
            final boolean yes = in.readIntLE() == YES;
            return new AnswerQuestion(in.readIntLE(), yes);
        });
    }
}
