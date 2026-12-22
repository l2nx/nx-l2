/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

@Builder(toBuilder = true)
public record SExQuestNpcLogList(int questId, List<Kills> kills) implements WirePacket {
    private static final int NPC_ID_OFFSET = 1_000_000;

    public SExQuestNpcLogList {
        kills = List.copyOf(kills);
    }

    @Builder(toBuilder = true)
    public record Kills(int npcId, int count) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0C9);
        out.writeIntLE(questId);
        out.writeByte(kills.size());
        kills.forEach(kind -> {
            out.writeIntLE(kind.npcId() + NPC_ID_OFFSET);
            // Of unknown meaning.
            out.writeByte(0);
            out.writeIntLE(kind.count());
        });
    }
}
