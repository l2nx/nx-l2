/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.List;

/** Puts items into the warehouse whose window is open. */
public record CWarehouseDepositList(List<WarehouseItem> items) implements WirePacket {
    public static final int OPCODE = 0x3B;

    public CWarehouseDepositList {
        items = List.copyOf(items);
    }

    public static CWarehouseDepositList decode(ByteBuf body) {
        return Bodies.parse("CWarehouseDepositList", body, in -> new CWarehouseDepositList(WarehouseItem.readAll(in)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        WarehouseItem.writeAll(out, items);
    }
}
