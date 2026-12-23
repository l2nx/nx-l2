/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.clan.command.AnswerAllianceInvitation;
import app.l2nx.highfive.clan.command.AnswerClanInvitation;
import app.l2nx.highfive.clan.command.AskClanName;
import app.l2nx.highfive.clan.command.AskCrest;
import app.l2nx.highfive.clan.command.ChangeSponsor;
import app.l2nx.highfive.clan.command.ChangeTitle;
import app.l2nx.highfive.clan.command.DeclareWar;
import app.l2nx.highfive.clan.command.DissolveAlliance;
import app.l2nx.highfive.clan.command.EndWar;
import app.l2nx.highfive.clan.command.ExchangeMembers;
import app.l2nx.highfive.clan.command.ExpelFromAlliance;
import app.l2nx.highfive.clan.command.ExpelFromClan;
import app.l2nx.highfive.clan.command.InviteToAlliance;
import app.l2nx.highfive.clan.command.InviteToClan;
import app.l2nx.highfive.clan.command.LeaveAlliance;
import app.l2nx.highfive.clan.command.LeaveClan;
import app.l2nx.highfive.clan.command.ManageRank;
import app.l2nx.highfive.clan.command.SetMemberRank;
import app.l2nx.highfive.clan.command.ShowAlliance;
import app.l2nx.highfive.clan.command.ShowClan;
import app.l2nx.highfive.clan.command.ShowMember;
import app.l2nx.highfive.clan.command.ShowMemberRank;
import app.l2nx.highfive.clan.command.ShowRanks;
import app.l2nx.highfive.clan.command.ShowWars;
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
        assertThat(ClanDecoders.title(body("42006f006200000054000000"), null)).isEqualTo(new ChangeTitle("Bob", "T"));
        assertThat(ClanDecoders.show(body(""), null)).isEqualTo(new ShowClan());
    }

    @Test
    void questions_shouldNameTheClanAndTheCrest() {
        assertThat(ClanDecoders.name(body("01000000"), null)).isEqualTo(new AskClanName(1));
        assertThat(ClanDecoders.crest(body("05000000"), null)).isEqualTo(new AskCrest(CrestType.PLEDGE, 5, 0));
        assertThat(ClanDecoders.allianceCrest(body("05000000"), null)).isEqualTo(new AskCrest(CrestType.ALLY, 5, 0));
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

    @Test
    void ranks_shouldBecomeCommands() {
        assertThat(ClanDecoders.ranks(body(""), null)).isEqualTo(new ShowRanks());
        assertThat(ClanDecoders.rank(body("0300000001000000"), null)).isEqualTo(new ManageRank(3, false, 0));
        assertThat(ClanDecoders.rank(body("030000000200000007000000"), null)).isEqualTo(new ManageRank(3, true, 7));
        assertThat(ClanDecoders.memberRank(body("0000000042006f0062000000"), null))
                .isEqualTo(new ShowMemberRank("Bob"));
        assertThat(ClanDecoders.setMemberRank(body("42006f006200000006000000"), null))
                .isEqualTo(new SetMemberRank("Bob", 6));
        assertThat(ClanDecoders.member(body("0000000042006f0062000000"), null)).isEqualTo(new ShowMember("Bob"));
        assertThat(ClanDecoders.sponsor(body("0100000042006f006200000041006c000000"), null))
                .isEqualTo(new ChangeSponsor(true, "Bob", "Al"));
    }

    @Test
    void exchange_shouldNameTheOtherMember_onlyWhenOneWasChosen() {
        assertThat(ClanDecoders.exchange(body("0100000042006f00620000006400000041006c000000"), null))
                .isEqualTo(new ExchangeMembers("Bob", 100, "Al"));
        assertThat(ClanDecoders.exchange(body("0000000042006f00620000006400000041006c000000"), null))
                .isEqualTo(new ExchangeMembers("Bob", 100, null));
    }

    @Test
    void wars_shouldBecomeCommands() {
        assertThat(ClanDecoders.declareWar(body("42006f0062000000"), null)).isEqualTo(new DeclareWar("Bob"));
        assertThat(ClanDecoders.stopWar(body("42006f0062000000"), null)).isEqualTo(new EndWar("Bob", false));
        assertThat(ClanDecoders.surrender(body("42006f0062000000"), null)).isEqualTo(new EndWar("Bob", true));
        assertThat(ClanDecoders.wars(body("0000000001000000"), null)).isEqualTo(new ShowWars(true));
        assertThat(ClanDecoders.wars(body("0000000000000000"), null)).isEqualTo(new ShowWars(false));
    }

    @Test
    void alliances_shouldBecomeCommands() {
        assertThat(ClanDecoders.inviteToAlliance(body("11000000"), null)).isEqualTo(new InviteToAlliance(17));
        assertThat(ClanDecoders.answerAlliance(body("01000000"), null)).isEqualTo(new AnswerAllianceInvitation(true));
        assertThat(ClanDecoders.answerAlliance(body("00000000"), null)).isEqualTo(new AnswerAllianceInvitation(false));
        assertThat(ClanDecoders.expelFromAlliance(body("42006f0062000000"), null))
                .isEqualTo(new ExpelFromAlliance("Bob"));
        assertThat(ClanDecoders.leaveAlliance(body(""), null)).isEqualTo(new LeaveAlliance());
        assertThat(ClanDecoders.dissolveAlliance(body(""), null)).isEqualTo(new DissolveAlliance());
        assertThat(ClanDecoders.showAlliance(body(""), null)).isEqualTo(new ShowAlliance());
    }

    private static ByteBuf body(String hex) {
        return Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex));
    }
}
