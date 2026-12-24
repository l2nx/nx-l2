/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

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
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public final class ClanDecoders {
    /** The only action with rights behind it. */
    private static final int SET_RANK = 2;

    private ClanDecoders() {}

    public static Object invite(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestJoinPledge", frame, in -> new InviteToClan(in.readIntLE(), in.readIntLE()));
    }

    public static Object answer(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestAnswerJoinPledge", frame, in -> new AnswerClanInvitation(in.readIntLE() != 0));
    }

    public static Object leave(ByteBuf frame, GameConnection connection) {
        return new LeaveClan();
    }

    public static Object expel(ByteBuf frame, GameConnection connection) {
        return new ExpelFromClan(Wire.readString(frame));
    }

    public static Object show(ByteBuf frame, GameConnection connection) {
        return new ShowClan();
    }

    public static Object name(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPledgeInfo", frame, in -> new AskClanName(in.readIntLE()));
    }

    public static Object crest(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPledgeCrest", frame, in -> new AskCrest(CrestType.PLEDGE, in.readIntLE(), 0));
    }

    public static Object allianceCrest(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestAllyCrest", frame, in -> new AskCrest(CrestType.ALLY, in.readIntLE(), 0));
    }

    public static Object largeCrest(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestExPledgeCrestLarge", frame, in -> new AskCrest(CrestType.PLEDGE_LARGE, in.readIntLE(), 0));
    }

    public static Object setCrest(ByteBuf frame, GameConnection connection) {
        return upload("SetPledgeCrest", CrestType.PLEDGE, frame);
    }

    public static Object setAllianceCrest(ByteBuf frame, GameConnection connection) {
        return upload("SetAllianceCrest", CrestType.ALLY, frame);
    }

    public static Object setLargeCrest(ByteBuf frame, GameConnection connection) {
        return upload("RequestExSetPledgeCrestLarge", CrestType.PLEDGE_LARGE, frame);
    }

    public static Object ranks(ByteBuf frame, GameConnection connection) {
        return new ShowRanks();
    }

    public static Object rank(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPledgePower", frame, in -> {
            final int rank = in.readIntLE();
            final boolean set = in.readIntLE() == SET_RANK;
            return new ManageRank(rank, set, set ? in.readIntLE() : 0);
        });
    }

    public static Object memberRank(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPledgeMemberPowerInfo", frame, in -> {
            in.skipBytes(Integer.BYTES);
            return new ShowMemberRank(Wire.readString(in));
        });
    }

    public static Object member(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPledgeMemberInfo", frame, in -> {
            in.skipBytes(Integer.BYTES);
            return new ShowMember(Wire.readString(in));
        });
    }

    public static Object setMemberRank(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestPledgeSetMemberPowerGrade",
                frame,
                in -> new SetMemberRank(Wire.readString(in), in.readIntLE()));
    }

    public static Object exchange(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPledgeReorganizeMember", frame, in -> {
            final boolean chosen = in.readIntLE() != 0;
            final String member = Wire.readString(in);
            final int subunit = in.readIntLE();
            final String other = Wire.readString(in);
            return new ExchangeMembers(member, subunit, chosen ? other : null);
        });
    }

    public static Object sponsor(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestPledgeSetAcademyMaster",
                frame,
                in -> new ChangeSponsor(in.readIntLE() != 0, Wire.readString(in), Wire.readString(in)));
    }

    public static Object inviteToAlliance(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestJoinAlly", frame, in -> new InviteToAlliance(in.readIntLE()));
    }

    public static Object answerAlliance(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestAnswerJoinAlly", frame, in -> new AnswerAllianceInvitation(in.readIntLE() != 0));
    }

    public static Object expelFromAlliance(ByteBuf frame, GameConnection connection) {
        return new ExpelFromAlliance(Wire.readString(frame));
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
        return Bodies.parse(
                "RequestGiveNickName", frame, in -> new ChangeTitle(Wire.readString(in), Wire.readString(in)));
    }

    public static Object declareWar(ByteBuf frame, GameConnection connection) {
        return new DeclareWar(Wire.readString(frame));
    }

    public static Object stopWar(ByteBuf frame, GameConnection connection) {
        return new EndWar(Wire.readString(frame), false);
    }

    public static Object surrender(ByteBuf frame, GameConnection connection) {
        return new EndWar(Wire.readString(frame), true);
    }

    public static Object wars(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPledgeWarList", frame, in -> {
            in.skipBytes(Integer.BYTES);
            return new ShowWars(in.readIntLE() != 0);
        });
    }

    private static UploadCrest upload(String packet, CrestType type, ByteBuf frame) {
        return Bodies.parse(packet, frame, in -> {
            final byte[] picture = new byte[Bodies.count(in.readIntLE(), in, 1)];
            in.readBytes(picture);
            return new UploadCrest(type, picture);
        });
    }
}
