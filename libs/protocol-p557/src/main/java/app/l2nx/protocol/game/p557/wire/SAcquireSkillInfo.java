/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** What one skill costs. The layout is that of the reference server, no frame of it was recorded. */
@Builder(toBuilder = true)
public record SAcquireSkillInfo(int skillId, int level, long points, int kind, List<Item> items) implements WirePacket {
    private static final int REQUIRED_ITEM = 99;
    private static final int ITEM_TAIL = 50;

    public SAcquireSkillInfo {
        items = List.copyOf(items);
    }

    public record Item(int itemId, long count) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x91);
        out.writeIntLE(skillId);
        out.writeIntLE(level);
        out.writeLongLE(points);
        out.writeIntLE(kind);
        out.writeIntLE(items.size());
        for (Item item : items) {
            out.writeIntLE(REQUIRED_ITEM);
            out.writeIntLE(item.itemId());
            out.writeLongLE(item.count());
            out.writeIntLE(ITEM_TAIL);
        }
    }
}
