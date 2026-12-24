/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

/** @param looks of the twelve pieces of a clan hall: 0 for none, 1 for a plain one, 2 for a rich one */
public record SAgitDecoInfo(int clanHallId, List<Integer> looks) implements WirePacket {
    public SAgitDecoInfo {
        looks = List.copyOf(looks);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFD);
        out.writeIntLE(clanHallId);
        looks.forEach(out::writeByte);
    }
}
