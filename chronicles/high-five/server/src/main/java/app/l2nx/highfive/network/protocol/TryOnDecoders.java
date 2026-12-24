/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.shop.command.TryOnItems;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;

public final class TryOnDecoders {
    // The client names each slot once.
    private static final int MOST = 100;

    private TryOnDecoders() {}

    public static Object tryOn(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPreviewItem", frame, in -> {
            in.skipBytes(Integer.BYTES);
            final int listId = in.readIntLE();
            final int size = in.readIntLE();
            if ((size < 0) || (size > MOST)) {
                throw new PacketDecodeException("Trying on " + size + " items");
            }
            final List<Integer> itemTemplateIds = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                itemTemplateIds.add(in.readIntLE());
            }
            return new TryOnItems(listId, itemTemplateIds);
        });
    }
}
