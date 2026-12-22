/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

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
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public final class ClanDecoders {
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

    private static UploadCrest upload(String packet, CrestType type, ByteBuf frame) {
        return Bodies.parse(packet, frame, in -> {
            final byte[] picture = new byte[Bodies.count(in.readIntLE(), in, 1)];
            in.readBytes(picture);
            return new UploadCrest(type, picture);
        });
    }
}
