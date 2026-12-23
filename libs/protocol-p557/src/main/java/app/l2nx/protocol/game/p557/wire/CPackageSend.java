/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.List;

/** Sends items to another character of the account. */
public record CPackageSend(int receiverId, List<WarehouseItem> items) implements WirePacket {
    public static final int OPCODE = 0xA8;

    public CPackageSend {
        items = List.copyOf(items);
    }

    public static CPackageSend decode(ByteBuf body) {
        return Bodies.parse("CPackageSend", body, in -> new CPackageSend(in.readIntLE(), WarehouseItem.readAll(in)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(receiverId);
        WarehouseItem.writeAll(out, items);
    }
}
