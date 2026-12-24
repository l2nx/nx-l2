/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** @param events a mask: what the client is to report when it notices it */
public record STutorialEnableClientEvent(int events) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xA8);
        out.writeIntLE(events);
    }
}
