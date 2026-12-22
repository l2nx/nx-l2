/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record STutorialShowHtml(String html) implements WirePacket {
    private static final int ORDINARY_WINDOW = 1;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xA6);
        out.writeIntLE(ORDINARY_WINDOW);
        Wire.writeString(out, html);
    }
}
