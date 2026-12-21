/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record SSsqInfo(int sky) implements WirePacket {
    public static SSsqInfo read(ByteBuf body) {
        return Bodies.parse("SSsqInfo", body, in -> new SSsqInfo(in.readUnsignedShortLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x73);
        out.writeShortLE(sky);
    }
}
