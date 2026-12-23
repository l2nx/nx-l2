/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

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
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.game.p557.wire.CAllianceCrest;
import app.l2nx.protocol.game.p557.wire.CAnswerJoinAlliance;
import app.l2nx.protocol.game.p557.wire.CAnswerJoinPledge;
import app.l2nx.protocol.game.p557.wire.CExReorganizePledgeMember;
import app.l2nx.protocol.game.p557.wire.CExSetAcademyMaster;
import app.l2nx.protocol.game.p557.wire.CExSetPledgePowerGrade;
import app.l2nx.protocol.game.p557.wire.CExViewPledgeMemberInfo;
import app.l2nx.protocol.game.p557.wire.CExViewPledgePower;
import app.l2nx.protocol.game.p557.wire.CExViewPledgeWarlist;
import app.l2nx.protocol.game.p557.wire.CGiveNickname;
import app.l2nx.protocol.game.p557.wire.CJoinAlliance;
import app.l2nx.protocol.game.p557.wire.CJoinPledge;
import app.l2nx.protocol.game.p557.wire.CManagePledgePower;
import app.l2nx.protocol.game.p557.wire.COustAllianceMemberPledge;
import app.l2nx.protocol.game.p557.wire.COustPledgeMember;
import app.l2nx.protocol.game.p557.wire.CPledgeCrest;
import app.l2nx.protocol.game.p557.wire.CPledgeInfo;
import app.l2nx.protocol.game.p557.wire.CStartPledgeWar;
import app.l2nx.protocol.game.p557.wire.CStopPledgeWar;
import io.netty.buffer.ByteBuf;

public final class ClanDecoders {
    private ClanDecoders() {}

    public static Object invite(ByteBuf frame, GameConnection connection) {
        final CJoinPledge packet = CJoinPledge.decode(frame);
        return new InviteToClan(packet.targetId(), packet.pledgeType());
    }

    public static Object answer(ByteBuf frame, GameConnection connection) {
        return new AnswerClanInvitation(CAnswerJoinPledge.decode(frame).answer() != 0);
    }

    public static Object leave(ByteBuf frame, GameConnection connection) {
        return new LeaveClan();
    }

    public static Object expel(ByteBuf frame, GameConnection connection) {
        return new ExpelFromClan(COustPledgeMember.decode(frame).name());
    }

    public static Object show(ByteBuf frame, GameConnection connection) {
        return new ShowClan();
    }

    public static Object name(ByteBuf frame, GameConnection connection) {
        return new AskClanName(CPledgeInfo.decode(frame).clanId());
    }

    public static Object crest(ByteBuf frame, GameConnection connection) {
        final CPledgeCrest packet = CPledgeCrest.decode(frame);
        return new AskCrest(CrestType.PLEDGE, packet.crestId(), packet.clanId());
    }

    public static Object allianceCrest(ByteBuf frame, GameConnection connection) {
        final CAllianceCrest packet = CAllianceCrest.decode(frame);
        return new AskCrest(CrestType.ALLY, packet.crestId(), packet.clanId());
    }

    public static Object setCrest(ByteBuf frame, GameConnection connection) {
        return upload("SetPledgeCrest", CrestType.PLEDGE, frame);
    }

    public static Object setAllianceCrest(ByteBuf frame, GameConnection connection) {
        return upload("SetAllianceCrest", CrestType.ALLY, frame);
    }

    public static Object ranks(ByteBuf frame, GameConnection connection) {
        return new ShowRanks();
    }

    public static Object rank(ByteBuf frame, GameConnection connection) {
        final CManagePledgePower packet = CManagePledgePower.decode(frame);
        return new ManageRank(packet.rank(), packet.action() == CManagePledgePower.SET, packet.privileges());
    }

    public static Object memberRank(ByteBuf frame, GameConnection connection) {
        return new ShowMemberRank(CExViewPledgePower.decode(frame).name());
    }

    public static Object member(ByteBuf frame, GameConnection connection) {
        return new ShowMember(CExViewPledgeMemberInfo.decode(frame).name());
    }

    public static Object setMemberRank(ByteBuf frame, GameConnection connection) {
        final CExSetPledgePowerGrade packet = CExSetPledgePowerGrade.decode(frame);
        return new SetMemberRank(packet.name(), packet.rank());
    }

    public static Object exchange(ByteBuf frame, GameConnection connection) {
        final CExReorganizePledgeMember packet = CExReorganizePledgeMember.decode(frame);
        return new ExchangeMembers(
                packet.name(), packet.pledgeType(), packet.selected() == 0 ? null : packet.otherName());
    }

    public static Object sponsor(ByteBuf frame, GameConnection connection) {
        final CExSetAcademyMaster packet = CExSetAcademyMaster.decode(frame);
        return new ChangeSponsor(packet.set() != 0, packet.memberName(), packet.otherName());
    }

    public static Object inviteToAlliance(ByteBuf frame, GameConnection connection) {
        return new InviteToAlliance(CJoinAlliance.decode(frame).targetId());
    }

    public static Object answerAlliance(ByteBuf frame, GameConnection connection) {
        return new AnswerAllianceInvitation(CAnswerJoinAlliance.decode(frame).response() != 0);
    }

    public static Object expelFromAlliance(ByteBuf frame, GameConnection connection) {
        return new ExpelFromAlliance(COustAllianceMemberPledge.decode(frame).clanName());
    }

    public static Object leaveAlliance(ByteBuf frame, GameConnection connection) {
        return new LeaveAlliance();
    }

    public static Object dissolveAlliance(ByteBuf frame, GameConnection connection) {
        return new DissolveAlliance();
    }

    public static Object showAlliance(ByteBuf frame, GameConnection connection) {
        return new ShowAlliance();
    }

    public static Object title(ByteBuf frame, GameConnection connection) {
        final CGiveNickname packet = CGiveNickname.decode(frame);
        return new ChangeTitle(packet.target(), packet.title());
    }

    public static Object declareWar(ByteBuf frame, GameConnection connection) {
        return new DeclareWar(CStartPledgeWar.decode(frame).clanName());
    }

    public static Object stopWar(ByteBuf frame, GameConnection connection) {
        return new EndWar(CStopPledgeWar.decode(frame).clanName(), false);
    }

    public static Object wars(ByteBuf frame, GameConnection connection) {
        return new ShowWars(CExViewPledgeWarlist.decode(frame).tab() != 0);
    }

    private static UploadCrest upload(String packet, CrestType type, ByteBuf frame) {
        return Bodies.parse(packet, frame, in -> {
            final byte[] picture = new byte[Bodies.count(in.readIntLE(), in, 1)];
            in.readBytes(picture);
            return new UploadCrest(type, picture);
        });
    }
}
