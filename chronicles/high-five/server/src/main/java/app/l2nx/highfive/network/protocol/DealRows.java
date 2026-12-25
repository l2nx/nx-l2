/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** The rows a body ends with: their number, then each of them in the same number of bytes. */
public final class DealRows {
    private DealRows() {}

    public static <T> List<T> read(ByteBuf in, int fewest, int bytes, Function<ByteBuf, T> row) {
        final int size = in.readIntLE();
        if ((size < fewest)
                || (size > GameSettings.INVENTORY.get().slots().most())
                || (((long) size * bytes) != in.readableBytes())) {
            throw new PacketDecodeException("A deal with " + size + " rows");
        }
        final List<T> rows = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            rows.add(row.apply(in));
        }
        return rows;
    }
}
