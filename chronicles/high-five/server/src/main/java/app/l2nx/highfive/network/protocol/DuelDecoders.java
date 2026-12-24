/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.duel.DuelAnswer;
import app.l2nx.highfive.duel.command.AnswerDuelChallenge;
import app.l2nx.highfive.duel.command.ChallengeToDuel;
import app.l2nx.highfive.duel.command.SurrenderDuel;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public final class DuelDecoders {
    private DuelDecoders() {}

    public static Object challenge(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestDuelStart", frame, in -> new ChallengeToDuel(Wire.readString(in), in.readIntLE() == 1));
    }

    public static Object answer(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestDuelAnswerStart", frame, in -> {
            // What kind of duel it is the challenge says, not the answer.
            in.skipBytes(2 * Integer.BYTES);
            return new AnswerDuelChallenge(
                    switch (in.readIntLE()) {
                        case 1 -> DuelAnswer.ACCEPTED;
                        case -1 -> DuelAnswer.REFUSES_ALL;
                        default -> DuelAnswer.DECLINED;
                    });
        });
    }

    public static Object surrender(ByteBuf frame, GameConnection connection) {
        return SurrenderDuel.INSTANCE;
    }
}
