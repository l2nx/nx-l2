/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** A vehicle starts or stops. */
public record SVehicleStart(int objectId, boolean sails) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xC0);
        out.writeIntLE(objectId);
        out.writeIntLE(sails ? 1 : 0);
    }
}
