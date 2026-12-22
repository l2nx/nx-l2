/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.question.command.AnswerQuestion;
import app.l2nx.protocol.game.p557.wire.CDlgAnswer;
import io.netty.buffer.ByteBuf;

public final class QuestionDecoders {
    private static final int YES = 1;

    private QuestionDecoders() {}

    public static Object answer(ByteBuf frame, GameConnection connection) {
        final CDlgAnswer packet = CDlgAnswer.decode(frame);
        return new AnswerQuestion(packet.requesterId(), packet.answer() == YES);
    }
}
