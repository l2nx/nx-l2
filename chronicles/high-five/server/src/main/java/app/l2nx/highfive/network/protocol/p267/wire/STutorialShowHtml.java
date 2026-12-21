/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record STutorialShowHtml(String html) implements WirePacket {
    public static STutorialShowHtml read(ByteBuf body) {
        return Bodies.parse("STutorialShowHtml", body, in -> new STutorialShowHtml(Wire.readString(in)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xA6);
        Wire.writeString(out, html);
    }
}
