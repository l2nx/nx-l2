/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** Saves a macro. */
public record CMakeMacro(Macro macro) implements WirePacket {
    public static final int OPCODE = 0xCD;

    public static CMakeMacro decode(ByteBuf body) {
        return Bodies.parse("CMakeMacro", body, in -> new CMakeMacro(Macro.read(in)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        macro.write(out);
    }
}
