/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** The rows of the lists a client sends about a private store. */
final class StoreRows {
    private StoreRows() {}

    /** @param fewestBytes of one row: a list that cannot be in the frame is refused before it is built */
    static <T> List<T> read(ByteBuf in, int fewestBytes, Function<ByteBuf, T> row) {
        final int size = in.readIntLE();
        if ((size < 0) || (((long) size * fewestBytes) > in.readableBytes())) {
            throw new PacketDecodeException(size + " rows in " + in.readableBytes() + " bytes");
        }
        final List<T> rows = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            rows.add(row.apply(in));
        }
        return rows;
    }

    /** Two lists of soul crystals, which the server does not keep. */
    static void skipSoulCrystals(ByteBuf in) {
        in.skipBytes(in.readUnsignedByte() * Integer.BYTES);
        in.skipBytes(in.readUnsignedByte() * Integer.BYTES);
    }
}
