/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.client;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record HeldItem(int objectId, int templateId, long count) {
    private static final int BLOCK_BYTES = 68;

    public static HeldItem read(ByteBuf in) {
        final ByteBuf block = in.readSlice(BLOCK_BYTES);
        final HeldItemBuilder item = builder().objectId(block.readIntLE()).templateId(block.readIntLE());
        block.skipBytes(Integer.BYTES); // place in the bag
        return item.count(block.readLongLE()).build();
    }
}
