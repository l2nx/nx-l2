/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * Offers an item.
 *
 * @param tradeId made up by the client: a player has only one exchange
 */
@Builder(toBuilder = true)
public record CTradeAdd(int tradeId, int objectId, long count) implements WirePacket {
    public static final int OPCODE = 0x1B;

    public static CTradeAdd decode(ByteBuf body) {
        return Bodies.parse("CTradeAdd", body, in -> new CTradeAdd(in.readIntLE(), in.readIntLE(), in.readLongLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(tradeId);
        out.writeIntLE(objectId);
        out.writeLongLE(count);
    }
}
