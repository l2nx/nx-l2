/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;

public record SGmViewQuestInfo(String playerName, List<Quest> quests) implements WirePacket {
    public SGmViewQuestInfo {
        quests = List.copyOf(quests);
    }

    public record Quest(int id, int step) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x99);
        Wire.writeString(out, playerName);
        if (quests.isEmpty()) {
            out.writeZero(5);
            return;
        }
        out.writeShortLE(quests.size());
        for (Quest quest : quests) {
            out.writeIntLE(quest.id());
            out.writeIntLE(quest.step());
        }
    }
}
