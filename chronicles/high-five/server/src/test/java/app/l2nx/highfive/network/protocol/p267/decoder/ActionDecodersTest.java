/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.action.command.ClearTarget;
import app.l2nx.highfive.action.command.ClickObject;
import app.l2nx.highfive.character.CoupleAnswer;
import app.l2nx.highfive.character.command.AnswerCoupleGesture;
import app.l2nx.highfive.character.command.UseAction;
import app.l2nx.highfive.pet.SummonOrder;
import app.l2nx.highfive.pet.command.OrderSummon;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ActionDecodersTest {
    @ParameterizedTest
    @CsvSource({"00, false", "01, true"})
    void action_shouldBeTheClickOnTheObject(String action, boolean shift) {
        assertThat(ActionDecoders.action(body("07000000" + "010000000200000003000000" + action), null))
                .isEqualTo(new ClickObject(7, shift));
    }

    @ParameterizedTest
    @CsvSource({"0000, true", "0100, false"})
    void targetCancel_shouldGiveUpTheCastFirst_whenTheClientSendsZero(String unselect, boolean abortCastFirst) {
        assertThat(ActionDecoders.targetCancel(body(unselect), null)).isEqualTo(new ClearTarget(abortCastFirst));
    }

    @Test
    void targetCancel_shouldFailAsABadPacket_whenTheBodyIsCutShort() {
        final ByteBuf cut = body("00");

        assertThatThrownBy(() -> ActionDecoders.targetCancel(cut, null)).isInstanceOf(PacketDecodeException.class);
    }

    @Test
    void use_shouldBeTheNumberOfTheAction() {
        assertThat(ActionDecoders.use(body("1a000000" + "00000000" + "00"), null))
                .isEqualTo(new UseAction(26));
    }

    @ParameterizedTest
    @CsvSource({"00000000, 00, false, false", "01000000, 00, true, false", "00000000, 01, false, true"})
    void use_shouldBeAnOrder_whenTheActionIsOneToASummon(String ctrl, String shift, boolean force, boolean standStill) {
        final OrderSummon expected = new OrderSummon(SummonOrder.byNumber(22), force, standStill);

        assertThat(ActionDecoders.use(body("16000000" + ctrl + shift), null)).isEqualTo(expected);
        assertThat(app.l2nx.highfive.network.protocol.p557.decoder.ActionDecoders.use(
                        body("16000000" + ctrl + shift), null))
                .isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"00000000, DECLINED", "01000000, ACCEPTED", "ffffffff, REFUSES_ALL"})
    void answerCouple_shouldBeTheAnswer(String number, CoupleAnswer answer) {
        assertThat(ActionDecoders.answerCouple(body("10000000" + number + "07000000"), null))
                .isEqualTo(new AnswerCoupleGesture(answer));
    }

    private static ByteBuf body(String hex) {
        return Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex));
    }
}
