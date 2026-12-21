/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record SNpcHtmlMessage(int npcId, String html, int itemId) implements WirePacket {
    public static SNpcHtmlMessage read(ByteBuf body) {
        return Bodies.parse(
                "SNpcHtmlMessage",
                body,
                in -> SNpcHtmlMessage.builder()
                        .npcId(in.readIntLE())
                        .html(Wire.readString(in))
                        .itemId(in.readIntLE())
                        .build());
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x19);
        out.writeIntLE(npcId);
        Wire.writeString(out, html);
        out.writeIntLE(itemId);
    }
}
