/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** @param seat of the static data of the client */
@Builder(toBuilder = true)
public record SChairSit(int objectId, int seat) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xED);
        out.writeIntLE(objectId);
        out.writeIntLE(seat);
    }
}
