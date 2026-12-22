/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.clan.command.AnswerClanInvitation;
import app.l2nx.highfive.clan.command.ExpelFromClan;
import app.l2nx.highfive.clan.command.InviteToClan;
import app.l2nx.highfive.clan.command.LeaveClan;
import app.l2nx.highfive.clan.command.ShowClan;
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
}
