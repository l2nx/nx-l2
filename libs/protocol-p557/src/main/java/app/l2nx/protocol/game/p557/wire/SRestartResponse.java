/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record SRestartResponse(boolean accepted) implements WirePacket {
    public static SRestartResponse read(ByteBuf body) {
        return new SRestartResponse(Bodies.parse("SRestartResponse", body, ByteBuf::readIntLE) != 0);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x71);
        out.writeIntLE(accepted ? 1 : 0);
    }
}
