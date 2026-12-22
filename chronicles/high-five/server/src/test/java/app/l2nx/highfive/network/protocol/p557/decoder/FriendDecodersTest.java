/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.friend.command.AnswerFriendInvitation;
import app.l2nx.highfive.friend.command.SayToFriend;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FriendDecodersTest {
    @ParameterizedTest
    @CsvSource({"0001000000, true", "0000000000, false", "00ffffffff, false"})
    void answer_shouldBeYesOnlyForOne_afterAByteOfUnknownMeaning(String body, boolean accepted) {
        assertThat(FriendDecoders.answer(body(body), null)).isEqualTo(new AnswerFriendInvitation(accepted));
    }

    @Test
    void say_shouldReadTheTextBeforeTheReceiver() {
        assertThat(FriendDecoders.say(body("48006900000042000000"), null)).isEqualTo(new SayToFriend("B", "Hi"));
    }

    private static ByteBuf body(String hex) {
        return Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex));
    }
}
