/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record STutorialShowHtml(String html) implements WirePacket {
    public static final int OPCODE = 0xA6;

    private static final int ORDINARY_WINDOW = 1;
    private static final int MAX_HTML = 17_200;

    public static STutorialShowHtml read(ByteBuf body) {
        return Bodies.parse("STutorialShowHtml", body, in -> {
            in.skipBytes(Integer.BYTES);
            return new STutorialShowHtml(Wire.readString(in, MAX_HTML));
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(ORDINARY_WINDOW);
        Wire.writeString(out, html);
    }
}
