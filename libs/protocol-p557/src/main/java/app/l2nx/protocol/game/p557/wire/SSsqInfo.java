/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** @param sky 0x100 normal, 0x101 of the dusk, 0x102 of the dawn */
public record SSsqInfo(int sky) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x73);
        out.writeShortLE(sky);
    }
}
