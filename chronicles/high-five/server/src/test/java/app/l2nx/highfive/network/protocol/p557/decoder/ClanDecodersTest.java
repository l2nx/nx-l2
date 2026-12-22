/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.clan.command.AnswerClanInvitation;
import app.l2nx.highfive.clan.command.ExpelFromClan;
import app.l2nx.highfive.clan.command.InviteToClan;
import app.l2nx.highfive.clan.command.LeaveClan;
import app.l2nx.highfive.clan.command.ShowClan;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

class ClanDecodersTest {
    @Test
    void bodies_shouldBecomeCommands() {
        assertThat(ClanDecoders.invite(body("1100000064000000"), null)).isEqualTo(new InviteToClan(17, 100));
        assertThat(ClanDecoders.answer(body("01000000"), null)).isEqualTo(new AnswerClanInvitation(true));
        assertThat(ClanDecoders.answer(body("00000000"), null)).isEqualTo(new AnswerClanInvitation(false));
        assertThat(ClanDecoders.leave(body(""), null)).isEqualTo(new LeaveClan());
        assertThat(ClanDecoders.expel(body("42006f0062000000"), null)).isEqualTo(new ExpelFromClan("Bob"));
        assertThat(ClanDecoders.show(body(""), null)).isEqualTo(new ShowClan());
    }

    private static ByteBuf body(String hex) {
        return Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex));
    }
}
