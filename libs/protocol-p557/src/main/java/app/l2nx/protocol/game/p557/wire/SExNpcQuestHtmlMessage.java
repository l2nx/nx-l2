/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** A page in the window of a quest. */
@Builder(toBuilder = true)
public record SExNpcQuestHtmlMessage(int npcObjectId, String html, int questId) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x08E);
        out.writeIntLE(npcObjectId);
        Wire.writeString(out, html);
        out.writeIntLE(questId);
    }
}
