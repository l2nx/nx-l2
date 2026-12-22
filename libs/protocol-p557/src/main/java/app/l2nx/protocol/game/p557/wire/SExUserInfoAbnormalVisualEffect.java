/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** @param transformationId 0 for none */
@Builder(toBuilder = true)
public record SExUserInfoAbnormalVisualEffect(int objectId, int transformationId, List<Integer> effectIds)
        implements WirePacket {
    public SExUserInfoAbnormalVisualEffect {
        effectIds = List.copyOf(effectIds);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x15B);
        out.writeIntLE(objectId);
        out.writeIntLE(transformationId);
        out.writeIntLE(effectIds.size());
        effectIds.forEach(out::writeShortLE);
    }
}
