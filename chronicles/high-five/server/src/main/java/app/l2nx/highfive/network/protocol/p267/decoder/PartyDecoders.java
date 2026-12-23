/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.party.PartyAnswer;
import app.l2nx.highfive.party.command.AnswerCommandChannelInvitation;
import app.l2nx.highfive.party.command.AnswerPartyDistribution;
import app.l2nx.highfive.party.command.AnswerPartyInvitation;
import app.l2nx.highfive.party.command.ChangePartyLeader;
import app.l2nx.highfive.party.command.DismissPartyFromChannel;
import app.l2nx.highfive.party.command.DismissPartyMember;
import app.l2nx.highfive.party.command.InviteToCommandChannel;
import app.l2nx.highfive.party.command.InviteToParty;
import app.l2nx.highfive.party.command.LeaveParty;
import app.l2nx.highfive.party.command.ProposePartyDistribution;
import app.l2nx.highfive.party.command.ShowPartyOfChannel;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public final class PartyDecoders {
    private PartyDecoders() {}

    public static Object invite(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestJoinParty",
                frame,
                in -> new InviteToParty(Wire.readString(in), PartyDistributionType.findById(in.readIntLE())));
    }

    public static Object answer(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestAnswerJoinParty",
                frame,
                in -> new AnswerPartyInvitation(
                        switch (in.readIntLE()) {
                            case 1 -> PartyAnswer.ACCEPTED;
                            case -1 -> PartyAnswer.REFUSES_ALL;
                            default -> PartyAnswer.DECLINED;
                        }));
    }

    public static Object leave(ByteBuf frame, GameConnection connection) {
        return new LeaveParty();
    }

    public static Object dismiss(ByteBuf frame, GameConnection connection) {
        return new DismissPartyMember(Wire.readString(frame));
    }

    public static Object changeLeader(ByteBuf frame, GameConnection connection) {
        return new ChangePartyLeader(Wire.readString(frame));
    }

    public static Object proposeDistribution(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestPartyLootModification",
                frame,
                in -> new ProposePartyDistribution(PartyDistributionType.findById(in.readIntLE())));
    }

    public static Object answerDistribution(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "AnswerPartyLootModification", frame, in -> new AnswerPartyDistribution(in.readIntLE() == 1));
    }

    public static Object inviteToChannel(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestExAskJoinMPCC", frame, in -> new InviteToCommandChannel(Wire.readString(in)));
    }

    public static Object answerChannel(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestExAcceptJoinMPCC", frame, in -> new AnswerCommandChannelInvitation(in.readIntLE() == 1));
    }

    public static Object dismissFromChannel(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestExOustFromMPCC", frame, in -> new DismissPartyFromChannel(Wire.readString(in)));
    }

    public static Object showPartyOfChannel(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestExMPCCShowPartyMembersInfo", frame, in -> new ShowPartyOfChannel(in.readIntLE()));
    }
}
