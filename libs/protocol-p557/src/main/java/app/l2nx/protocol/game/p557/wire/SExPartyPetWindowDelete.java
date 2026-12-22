/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record SExPartyPetWindowDelete(int objectId, int summonType, int ownerId) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x06B);
        out.writeIntLE(objectId);
        out.writeByte(summonType);
        out.writeIntLE(ownerId);
    }
}
