/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

public record SExCursedWeaponList(List<Integer> itemIds) implements WirePacket {
    public SExCursedWeaponList {
        itemIds = List.copyOf(itemIds);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x047);
        out.writeIntLE(itemIds.size());
        itemIds.forEach(out::writeIntLE);
    }
}
