/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.action.command.ClearTarget;
import app.l2nx.highfive.action.command.ClickObject;
import app.l2nx.highfive.character.CoupleAnswer;
import app.l2nx.highfive.character.command.AnswerCoupleGesture;
import app.l2nx.highfive.character.command.UseAction;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.CoupleAnswers;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.game.p557.clientpackets.CAction;
import app.l2nx.protocol.game.p557.clientpackets.CTargetUnselected;
import io.netty.buffer.ByteBuf;

public final class ActionDecoders {
    private ActionDecoders() {}

    public static Object action(ByteBuf frame, GameConnection connection) {
        final CAction packet = CAction.decode(frame);
        return new ClickObject(packet.objectId(), packet.shiftPressed());
    }

    public static Object targetUnselected(ByteBuf frame, GameConnection connection) {
        return new ClearTarget(!CTargetUnselected.decode(frame).targetLost());
    }

    public static Object use(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("CIconAction", frame, in -> {
            final UseAction action = new UseAction(in.readIntLE());
            in.skipBytes(Integer.BYTES + Byte.BYTES); // ctrl and shift, for a pet
            return action;
        });
    }

    public static Object answerCouple(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("CExAnswerCoupleAction", frame, in -> {
            in.skipBytes(Integer.BYTES); // the gesture, which the server knows
            final CoupleAnswer answer = CoupleAnswers.of(in.readIntLE());
            in.skipBytes(Integer.BYTES); // who asked
            return new AnswerCoupleGesture(answer);
        });
    }
}
