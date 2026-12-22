/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/**
 * Takes sold items back from an NPC.
 *
 * @param positions in the refund list the client shows, from 0
 */
@Builder(toBuilder = true)
public record CExRefundReq(int listId, List<Integer> positions) implements WirePacket {
    public static final int EX_OPCODE = 0x75;

    public CExRefundReq {
        positions = List.copyOf(positions);
    }

    public static CExRefundReq decode(ByteBuf body) {
        return Bodies.parse(
                "CExRefundReq",
                body,
                in -> new CExRefundReq(in.readIntLE(), StoreRows.read(in, Integer.BYTES, ByteBuf::readIntLE)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(listId);
        out.writeIntLE(positions.size());
        positions.forEach(out::writeIntLE);
    }
}
