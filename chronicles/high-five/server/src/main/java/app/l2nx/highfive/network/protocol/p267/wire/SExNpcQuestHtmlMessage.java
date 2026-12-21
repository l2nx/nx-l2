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
public record SExNpcQuestHtmlMessage(int npcId, String html, int questId) implements WirePacket {
    public static SExNpcQuestHtmlMessage read(ByteBuf body) {
        return Bodies.parse(
                "SExNpcQuestHtmlMessage",
                body,
                in -> SExNpcQuestHtmlMessage.builder()
                        .npcId(in.readIntLE())
                        .html(Wire.readString(in))
                        .questId(in.readIntLE())
                        .build());
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x8D);
        out.writeIntLE(npcId);
        Wire.writeString(out, html);
        out.writeIntLE(questId);
    }
}
