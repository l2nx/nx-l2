/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

public record SExGetBossRecord(int rank, int total, List<Boss> bosses) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x034);
        out.writeIntLE(rank);
        out.writeIntLE(total);
        out.writeIntLE(bosses.size());
        if (bosses.isEmpty()) {
            out.writeZero(3 * Integer.BYTES);
        }
        for (Boss boss : bosses) {
            out.writeIntLE(boss.npcId());
            out.writeIntLE(boss.points());
            out.writeIntLE(0);
        }
    }

    public record Boss(int npcId, int points) {}
}
