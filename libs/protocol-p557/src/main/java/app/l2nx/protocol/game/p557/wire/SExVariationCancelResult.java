/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** Whether the options are off. No real client has confirmed it. */
public record SExVariationCancelResult(boolean succeeded) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x59);
        out.writeIntLE(succeeded ? 1 : 0);
    }
}
