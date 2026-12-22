/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.clan.command.AnswerClanInvitation;
import app.l2nx.highfive.clan.command.ExpelFromClan;
import app.l2nx.highfive.clan.command.InviteToClan;
import app.l2nx.highfive.clan.command.LeaveClan;
import app.l2nx.highfive.clan.command.ShowClan;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.game.p557.wire.CAnswerJoinPledge;
import app.l2nx.protocol.game.p557.wire.CJoinPledge;
import app.l2nx.protocol.game.p557.wire.COustPledgeMember;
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
}
