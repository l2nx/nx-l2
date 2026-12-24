/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.territory.command.ChangeTerritoryWarEntry;
import app.l2nx.highfive.territory.command.ShowTerritories;
import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public final class TerritoryDecoders {
    private TerritoryDecoders() {}

    public static Object show(ByteBuf frame, GameConnection connection) {
        return ShowTerritories.INSTANCE;
    }

    public static Object changeEntry(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestJoinDominionWar",
                frame,
                in -> new ChangeTerritoryWarEntry(in.readIntLE(), in.readIntLE() == 1, in.readIntLE() == 1));
    }
}
