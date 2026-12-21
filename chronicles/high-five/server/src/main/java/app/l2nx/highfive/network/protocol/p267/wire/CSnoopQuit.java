/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record CSnoopQuit(int snoopedId) {
    public static final int OPCODE = 0xB4;

    public static CSnoopQuit decode(ByteBuf body) {
        return Bodies.parse("CSnoopQuit", body, in -> new CSnoopQuit(in.readIntLE()));
    }

    public void encode(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(snoopedId);
    }
}
