/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.Objects;

/** @param line what the player wrote behind {@code //}. As in High Five, not confirmed by a client. */
public record CBuilderCommand(String line) implements WirePacket {
    public static final int OPCODE = 0x74;

    private static final int MAX_LINE = 4_096;

    public CBuilderCommand {
        Objects.requireNonNull(line, "line");
    }

    public static CBuilderCommand decode(ByteBuf body) {
        return Bodies.parse("CBuilderCommand", body, in -> new CBuilderCommand(Wire.readString(in, MAX_LINE)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        Wire.writeString(out, line);
    }
}
