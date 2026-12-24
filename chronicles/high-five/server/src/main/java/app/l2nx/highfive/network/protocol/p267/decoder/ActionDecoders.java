/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.action.command.ClearTarget;
import app.l2nx.highfive.action.command.ClickObject;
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
import app.l2nx.protocol.game.p267.clientpackets.CAction;
import io.netty.buffer.ByteBuf;

public final class ActionDecoders {
    private static final int CLICK = 0;

    private ActionDecoders() {}

    public static Object action(ByteBuf frame, GameConnection connection) {
        final CAction packet = CAction.decode(frame);
        return new ClickObject(packet.objectId(), packet.actionId() != CLICK);
    }

    /** 0 gives up a running cast first, anything else drops the target at once. */
    public static Object targetCancel(ByteBuf frame, GameConnection connection) {
        return new ClearTarget(Bodies.parse("RequestTargetCancel", frame, ByteBuf::readShortLE) == 0);
    }

    public static Object use(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestActionUse", frame, in -> {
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
        return Bodies.parse("AnswerCoupleAction", frame, in -> {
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
