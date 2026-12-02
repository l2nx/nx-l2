/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** The item id that may follow the point type is not carried: decode ignores it and encode sends none. */
public record RequestRestartPoint(int pointType) implements GameClientPacket {
    public static final int TOWN = 0;
    public static final int CLAN_HALL = 1;
    public static final int CASTLE = 2;
    public static final int FORTRESS = 3;
    public static final int SIEGE_HQ = 4;
    public static final int IN_PLACE = 5;

    public static RequestRestartPoint decode(ByteBuf body) {
        return Bodies.parse("RequestRestartPoint", body, in -> new RequestRestartPoint(in.readIntLE()));
    }

    @Override
    public void encode(ByteBuf out) {
        out.writeByte(GameClientOpcode.REQUEST_RESTART_POINT.opcode());
        out.writeIntLE(pointType);
    }
}
