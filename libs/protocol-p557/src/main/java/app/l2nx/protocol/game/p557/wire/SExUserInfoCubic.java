/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** @param agathionId 0 for none */
@Builder(toBuilder = true)
public record SExUserInfoCubic(int objectId, int agathionId, List<Integer> cubicIds) implements WirePacket {
    public SExUserInfoCubic {
        cubicIds = List.copyOf(cubicIds);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x15A);
        out.writeIntLE(objectId);
        out.writeIntLE(agathionId);
        // Agathions besides the main one.
        out.writeZero(4);
        out.writeIntLE(cubicIds.size());
        cubicIds.forEach(out::writeShortLE);
    }
}
