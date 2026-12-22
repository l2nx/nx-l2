/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.party.PartyAnswer;
import app.l2nx.highfive.party.command.AnswerPartyDistribution;
import app.l2nx.highfive.party.command.AnswerPartyInvitation;
import app.l2nx.highfive.party.command.ChangePartyLeader;
import app.l2nx.highfive.party.command.DismissPartyMember;
import app.l2nx.highfive.party.command.InviteToParty;
import app.l2nx.highfive.party.command.LeaveParty;
import app.l2nx.highfive.party.command.ProposePartyDistribution;
import app.l2nx.protocol.game.p557.wire.CAnswerJoinParty;
import app.l2nx.protocol.game.p557.wire.CExHandOverPartyMaster;
import app.l2nx.protocol.game.p557.wire.CExPartyLootingModify;
import app.l2nx.protocol.game.p557.wire.CExPartyLootingModifyAgreement;
import app.l2nx.protocol.game.p557.wire.CJoinParty;
import app.l2nx.protocol.game.p557.wire.COustPartyMember;
import io.netty.buffer.ByteBuf;

public final class PartyDecoders {
    private PartyDecoders() {}

    public static Object invite(ByteBuf frame, GameConnection connection) {
        final CJoinParty packet = CJoinParty.decode(frame);
        return new InviteToParty(packet.name(), PartyDistributionType.findById(packet.distribution()));
    }

    public static Object answer(ByteBuf frame, GameConnection connection) {
        return new AnswerPartyInvitation(
                switch (CAnswerJoinParty.decode(frame).response()) {
                    case 1 -> PartyAnswer.ACCEPTED;
                    case -1 -> PartyAnswer.REFUSES_ALL;
                    default -> PartyAnswer.DECLINED;
                });
    }

    public static Object leave(ByteBuf frame, GameConnection connection) {
        return new LeaveParty();
    }

    public static Object dismiss(ByteBuf frame, GameConnection connection) {
        return new DismissPartyMember(COustPartyMember.decode(frame).name());
    }

    public static Object changeLeader(ByteBuf frame, GameConnection connection) {
        return new ChangePartyLeader(CExHandOverPartyMaster.decode(frame).name());
    }

    public static Object proposeDistribution(ByteBuf frame, GameConnection connection) {
        return new ProposePartyDistribution(PartyDistributionType.findById(
                CExPartyLootingModify.decode(frame).distribution()));
    }

    public static Object answerDistribution(ByteBuf frame, GameConnection connection) {
        return new AnswerPartyDistribution(
                CExPartyLootingModifyAgreement.decode(frame).answer() == 1);
    }
}
