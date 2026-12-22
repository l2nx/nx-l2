/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.Objects;

/** A command of a page in the tutorial window. */
public record CTutorialPassCmdToServer(String command) implements WirePacket {
    public static final int OPCODE = 0x86;

    private static final int MAX_COMMAND = 4_096;

    public CTutorialPassCmdToServer {
        Objects.requireNonNull(command, "command");
    }

    public static CTutorialPassCmdToServer decode(ByteBuf body) {
        return Bodies.parse(
                "CTutorialPassCmdToServer", body, in -> new CTutorialPassCmdToServer(Wire.readString(in, MAX_COMMAND)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        Wire.writeString(out, command);
    }
}
