/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.clan.command.AnswerClanInvitation;
import app.l2nx.highfive.clan.command.AskClanName;
import app.l2nx.highfive.clan.command.AskCrest;
import app.l2nx.highfive.clan.command.ExpelFromClan;
import app.l2nx.highfive.clan.command.InviteToClan;
import app.l2nx.highfive.clan.command.LeaveClan;
import app.l2nx.highfive.clan.command.ShowClan;
import app.l2nx.highfive.clan.command.UploadCrest;
import app.l2nx.highfive.entity.clan.enums.CrestType;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.game.p557.wire.CAllianceCrest;
import app.l2nx.protocol.game.p557.wire.CAnswerJoinPledge;
import app.l2nx.protocol.game.p557.wire.CJoinPledge;
import app.l2nx.protocol.game.p557.wire.COustPledgeMember;
import app.l2nx.protocol.game.p557.wire.CPledgeCrest;
import app.l2nx.protocol.game.p557.wire.CPledgeInfo;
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

    private static UploadCrest upload(String packet, CrestType type, ByteBuf frame) {
        return Bodies.parse(packet, frame, in -> {
            final byte[] picture = new byte[Bodies.count(in.readIntLE(), in, 1)];
            in.readBytes(picture);
            return new UploadCrest(type, picture);
        });
    }
}
