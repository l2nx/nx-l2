/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * Turns the automatic use of shots on or off.
 *
 * @param kind number of the {@link AutoShotKind}, as the client sent it
 */
@Builder(toBuilder = true)
public record CExAutoSoulshot(int itemId, boolean active, int kind) implements WirePacket {
    public static final int EX_OPCODE = 0x0D;

    public static CExAutoSoulshot decode(ByteBuf body) {
        return Bodies.parse(
                "CExAutoSoulshot",
                body,
                in -> new CExAutoSoulshot(in.readIntLE(), in.readIntLE() != 0, in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(itemId);
        out.writeIntLE(active ? 1 : 0);
        out.writeIntLE(kind);
    }
}
