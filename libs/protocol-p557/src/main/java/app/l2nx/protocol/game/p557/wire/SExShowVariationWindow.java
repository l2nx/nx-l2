/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** Opens the window of augmenting, or that of taking options off. No real client has confirmed it. */
public record SExShowVariationWindow(boolean removal) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(removal ? 0x53 : 0x52);
    }
}
