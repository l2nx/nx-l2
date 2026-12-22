/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** @param quests the state of each is its step, or with the highest bit set a mask of the steps that were done */
public record SQuestlist(List<Quest> quests) implements WirePacket {
    public SQuestlist {
        quests = List.copyOf(quests);
    }

    @Builder(toBuilder = true)
    public record Quest(int id, int state) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x86);
        out.writeShortLE(quests.size());
        quests.forEach(quest -> {
            out.writeIntLE(quest.id());
            out.writeIntLE(quest.state());
        });
        // Not known what they say; High Five has half as many, also empty.
        out.writeZero(256);
    }
}
