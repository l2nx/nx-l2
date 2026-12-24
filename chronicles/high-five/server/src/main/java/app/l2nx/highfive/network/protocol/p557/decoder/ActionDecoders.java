/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.action.command.ClearTarget;
import app.l2nx.highfive.action.command.ClickObject;
import app.l2nx.highfive.action.command.SelectTarget;
import app.l2nx.highfive.character.CoupleAnswer;
import app.l2nx.highfive.character.command.AnswerCoupleGesture;
import app.l2nx.highfive.character.command.UseAction;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.CoupleAnswers;
import app.l2nx.highfive.pet.SummonOrder;
import app.l2nx.highfive.pet.command.OrderSummon;
import app.l2nx.highfive.vehicle.AirshipAction;
import app.l2nx.highfive.vehicle.command.UseAirshipAction;
import app.l2nx.highfive.vitality.command.Recommend;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.game.p557.clientpackets.CAction;
import app.l2nx.protocol.game.p557.clientpackets.CTargetUnselected;
import app.l2nx.protocol.game.p557.wire.CExTargetActionMenu;
import io.netty.buffer.ByteBuf;

public final class ActionDecoders {
    private ActionDecoders() {}

    public static Object action(ByteBuf frame, GameConnection connection) {
        final CAction packet = CAction.decode(frame);
        return new ClickObject(packet.objectId(), packet.shiftPressed());
    }

    public static Object select(ByteBuf frame, GameConnection connection) {
        return new SelectTarget(CExTargetActionMenu.decode(frame).objectId());
    }

    public static Object targetUnselected(ByteBuf frame, GameConnection connection) {
        return new ClearTarget(!CTargetUnselected.decode(frame).targetLost());
    }

    public static Object use(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("CIconAction", frame, in -> {
            final int number = in.readIntLE();
            final boolean ctrl = in.readIntLE() == 1;
            final boolean shift = in.readByte() == 1;
            final AirshipAction airshipAction = AirshipAction.byNumber(number);
            if (airshipAction != null) {
                return new UseAirshipAction(airshipAction);
            }
            final SummonOrder order = SummonOrder.byNumber(number);
            return order == null
                    ? new UseAction(number)
                    : OrderSummon.builder()
                            .order(order)
                            .force(ctrl)
                            .standStill(shift)
                            .build();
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

    public static Object recommend(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestVoteNew", frame, in -> new Recommend(in.readIntLE()));
    }
}
