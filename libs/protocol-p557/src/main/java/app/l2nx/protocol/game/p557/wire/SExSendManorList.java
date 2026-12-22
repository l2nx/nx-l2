/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;

public record SExSendManorList(List<Integer> castleIds) implements WirePacket {
    public SExSendManorList {
        castleIds = List.copyOf(castleIds);
    }

    public static SExSendManorList read(ByteBuf body) {
        return Bodies.parse("SExSendManorList", body, in -> {
            final int count = Bodies.count(in.readIntLE(), in, Integer.BYTES);
            final List<Integer> castleIds = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                castleIds.add(in.readIntLE());
            }
            return new SExSendManorList(castleIds);
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x22);
        out.writeIntLE(castleIds.size());
        castleIds.forEach(out::writeIntLE);
    }
}
