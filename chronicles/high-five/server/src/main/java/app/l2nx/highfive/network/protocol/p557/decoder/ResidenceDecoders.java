/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.residence.command.ShowCastles;
import app.l2nx.highfive.residence.command.ShowClanHalls;
import app.l2nx.highfive.residence.command.ShowFortressMap;
import app.l2nx.highfive.residence.command.ShowFortresses;
import app.l2nx.highfive.residence.command.ShowSeeds;
import app.l2nx.protocol.game.p557.wire.CExShowFortressMapInfo;
import io.netty.buffer.ByteBuf;

public final class ResidenceDecoders {
    private ResidenceDecoders() {}

    public static Object castles(ByteBuf frame, GameConnection connection) {
        return ShowCastles.INSTANCE;
    }

    public static Object fortresses(ByteBuf frame, GameConnection connection) {
        return ShowFortresses.INSTANCE;
    }

    public static Object clanHalls(ByteBuf frame, GameConnection connection) {
        return ShowClanHalls.INSTANCE;
    }

    public static Object seeds(ByteBuf frame, GameConnection connection) {
        return ShowSeeds.INSTANCE;
    }

    public static Object fortressMap(ByteBuf frame, GameConnection connection) {
        return new ShowFortressMap(CExShowFortressMapInfo.decode(frame).fortressId());
    }
}
