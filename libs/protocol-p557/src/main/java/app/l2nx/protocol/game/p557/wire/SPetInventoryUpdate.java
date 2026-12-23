/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.SInventoryUpdate.Change;
import io.netty.buffer.ByteBuf;
import java.util.List;

public record SPetInventoryUpdate(List<Change> changes) implements WirePacket {
    public static final int OPCODE = 0xB4;

    public SPetInventoryUpdate {
        changes = List.copyOf(changes);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeShortLE(changes.size());
        for (Change change : changes) {
            out.writeShortLE(change.type().code());
            ItemList.write(out, change.item());
        }
    }
}
