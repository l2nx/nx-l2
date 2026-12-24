/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.fishing.command.ShowFishingRanking;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.raidboss.command.ShowRaidPoints;
import app.l2nx.highfive.sevensigns.command.ShowSevenSigns;
import app.l2nx.highfive.sevensigns.command.ShowSevenSigns.Page;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;

public final class RecordDecoders {
    private RecordDecoders() {}

    public static Object sevenSigns(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestSSQStatus", frame, in -> {
            final int page = in.readByte();
            if ((page < 1) || (page > Page.values().length)) {
                throw new PacketDecodeException("The page " + page + " of the Seven Signs");
            }
            return new ShowSevenSigns(Page.values()[page - 1]);
        });
    }

    public static Object raidPoints(ByteBuf frame, GameConnection connection) {
        return ShowRaidPoints.INSTANCE;
    }

    public static Object fishing(ByteBuf frame, GameConnection connection) {
        return ShowFishingRanking.INSTANCE;
    }
}
