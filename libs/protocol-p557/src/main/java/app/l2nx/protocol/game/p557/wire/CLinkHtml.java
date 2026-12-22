/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.Objects;

/** A link to another page. */
public record CLinkHtml(String path) implements WirePacket {
    public static final int OPCODE = 0x22;

    private static final int MAX_PATH = 4_096;

    public CLinkHtml {
        Objects.requireNonNull(path, "path");
    }

    public static CLinkHtml decode(ByteBuf body) {
        return Bodies.parse("CLinkHtml", body, in -> new CLinkHtml(Wire.readString(in, MAX_PATH)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        Wire.writeString(out, path);
    }
}
