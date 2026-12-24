/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

/** @param itemIds what is tried on, for each of the first 19 slots of the client; 0 where nothing is */
public record SBuyPreviewInfo(List<Integer> itemIds) implements WirePacket {
    // Of a High Five client; how many this one counts is not known.
    private static final int SLOTS = 25;

    public SBuyPreviewInfo {
        itemIds = List.copyOf(itemIds);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xF6);
        out.writeIntLE(SLOTS);
        itemIds.forEach(out::writeIntLE);
    }
}
