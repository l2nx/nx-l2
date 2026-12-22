/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.clan.command.AnswerClanInvitation;
import app.l2nx.highfive.clan.command.AskClanName;
import app.l2nx.highfive.clan.command.AskCrest;
import app.l2nx.highfive.clan.command.ExpelFromClan;
import app.l2nx.highfive.clan.command.InviteToClan;
import app.l2nx.highfive.clan.command.LeaveClan;
import app.l2nx.highfive.clan.command.ShowClan;
import app.l2nx.highfive.clan.command.UploadCrest;
import app.l2nx.highfive.entity.clan.enums.CrestType;
import app.l2nx.protocol.codec.PacketDecodeException;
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

    @Test
    void questions_shouldNameTheClanAndTheCrest() {
        assertThat(ClanDecoders.name(body("01000000"), null)).isEqualTo(new AskClanName(1));
        assertThat(ClanDecoders.crest(body("0100000005000000"), null)).isEqualTo(new AskCrest(CrestType.PLEDGE, 5, 1));
        assertThat(ClanDecoders.allianceCrest(body("4d000000050000000900000001000000"), null))
                .isEqualTo(new AskCrest(CrestType.ALLY, 5, 1));
    }

    @Test
    void upload_shouldBeAsLongAsItSays() {
        assertThat(((UploadCrest) ClanDecoders.setCrest(body("020000000102"), null)).picture())
                .containsExactly(1, 2);
        assertThat(((UploadCrest) ClanDecoders.setAllianceCrest(body("00000000"), null)).picture())
                .isEmpty();
        assertThatThrownBy(() -> ClanDecoders.setCrest(body("030000000102"), null))
                .isInstanceOf(PacketDecodeException.class);
        assertThatThrownBy(() -> ClanDecoders.setCrest(body("FFFFFFFF"), null))
                .isInstanceOf(PacketDecodeException.class);
    }

    private static ByteBuf body(String hex) {
        return Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex));
    }
}
