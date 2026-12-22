/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;

/** An item that goes into or out of a warehouse, and how many of it. */
@Builder(toBuilder = true)
public record WarehouseItem(int objectId, long count) {
    private static final int BYTES = Integer.BYTES + Long.BYTES;

    static List<WarehouseItem> readAll(ByteBuf in) {
        final int size = in.readIntLE();
        if ((size < 0) || (((long) size * BYTES) > in.readableBytes())) {
            throw new PacketDecodeException(size + " items in " + in.readableBytes() + " bytes");
        }
        final List<WarehouseItem> items = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            items.add(new WarehouseItem(in.readIntLE(), in.readLongLE()));
        }
        return items;
    }

    static void writeAll(ByteBuf out, List<WarehouseItem> items) {
        out.writeIntLE(items.size());
        for (WarehouseItem item : items) {
            out.writeIntLE(item.objectId());
            out.writeLongLE(item.count());
        }
    }
}
