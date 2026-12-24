/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/**
 * Opens the window of augmenting, or that of taking options off. The client itself reads three fields in the first:
 * whether an event goes on, and what percent of the gemstones and of the fee it asks for. No real client has confirmed
 * the values.
 */
public record SExShowVariationWindow(boolean removal) implements WirePacket {
    private static final int WHOLE = 100;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(removal ? 0x53 : 0x52);
        if (!removal) {
            out.writeByte(0);
            out.writeIntLE(WHOLE);
            out.writeIntLE(WHOLE);
        }
    }
}
