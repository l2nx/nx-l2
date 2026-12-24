/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** In milliseconds. */
public record SSetSummonRemainTime(int whole, int remaining) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD1);
        out.writeIntLE(whole);
        out.writeIntLE(remaining);
    }
}
