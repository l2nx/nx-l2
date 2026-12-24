/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.siege.SiegeEntry;
import app.l2nx.highfive.siege.command.ChangeSiegeEntry;
import app.l2nx.highfive.siege.command.ChooseSiegeTime;
import app.l2nx.highfive.siege.command.DecideSiegeDefender;
import app.l2nx.highfive.siege.command.ShowFortressSieges;
import app.l2nx.highfive.siege.command.ShowSiegeAttackers;
import app.l2nx.highfive.siege.command.ShowSiegeDefenders;
import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.time.Instant;

public final class SiegeDecoders {
    private SiegeDecoders() {}

    public static Object attackers(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestSiegeAttackerList", frame, in -> new ShowSiegeAttackers(in.readIntLE()));
    }

    public static Object defenders(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestSiegeDefenderList", frame, in -> new ShowSiegeDefenders(in.readIntLE()));
    }

    public static Object changeEntry(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestJoinSiege", frame, in -> {
            final int residenceId = in.readIntLE();
            final boolean attacks = in.readIntLE() == 1;
            final boolean joins = in.readIntLE() == 1;
            final SiegeEntry side = attacks ? SiegeEntry.ATTACK : SiegeEntry.DEFEND;
            return new ChangeSiegeEntry(residenceId, joins ? side : SiegeEntry.WITHDRAW);
        });
    }

    public static Object decideDefender(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestConfirmSiegeWaitingList",
                frame,
                in -> new DecideSiegeDefender(in.readIntLE(), in.readIntLE(), in.readIntLE() == 1));
    }

    public static Object chooseTime(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestSetCastleSiegeTime",
                frame,
                in -> new ChooseSiegeTime(in.readIntLE(), Instant.ofEpochSecond(in.readIntLE())));
    }

    public static Object fortresses(ByteBuf frame, GameConnection connection) {
        return ShowFortressSieges.INSTANCE;
    }
}
