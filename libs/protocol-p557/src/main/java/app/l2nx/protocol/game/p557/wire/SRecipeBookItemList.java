/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

/** The layout is that of a reference server, no client has confirmed it. */
public record SRecipeBookItemList(int kind, int maxMp, List<Integer> recipeIds) implements WirePacket {
    public static final int DWARVEN = 0;
    public static final int COMMON = 1;

    public SRecipeBookItemList {
        recipeIds = List.copyOf(recipeIds);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xDC);
        out.writeIntLE(kind);
        out.writeIntLE(maxMp);
        writeNumbered(out, recipeIds);
    }

    static void writeNumbered(ByteBuf out, List<Integer> recipeIds) {
        out.writeIntLE(recipeIds.size());
        for (int i = 0; i < recipeIds.size(); i++) {
            out.writeIntLE(recipeIds.get(i));
            out.writeIntLE(i + 1);
        }
    }
}
