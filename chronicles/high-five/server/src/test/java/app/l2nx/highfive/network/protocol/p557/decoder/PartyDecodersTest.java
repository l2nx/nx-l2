/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.party.PartyAnswer;
import app.l2nx.highfive.party.command.AnswerPartyInvitation;
import app.l2nx.highfive.party.command.InviteToParty;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PartyDecodersTest {
    private static final String BOB = "42006f0062000000";

    @Test
    void invite_shouldNameNoDistribution_whenTheServerDoesNotKnowIt() {
        assertThat(PartyDecoders.invite(body(BOB + "01000000"), null))
                .isEqualTo(new InviteToParty("Bob", PartyDistributionType.RANDOM));
        assertThat(PartyDecoders.invite(body(BOB + "63000000"), null)).isEqualTo(new InviteToParty("Bob", null));
    }

    @ParameterizedTest
    @CsvSource({"01000000, ACCEPTED", "00000000, DECLINED", "ffffffff, REFUSES_ALL", "02000000, DECLINED"})
    void answer_shouldBeYesOnlyForOne(String number, PartyAnswer expected) {
        assertThat(PartyDecoders.answer(body(number), null)).isEqualTo(new AnswerPartyInvitation(expected));
    }

    private static ByteBuf body(String hex) {
        return Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex));
    }
}
