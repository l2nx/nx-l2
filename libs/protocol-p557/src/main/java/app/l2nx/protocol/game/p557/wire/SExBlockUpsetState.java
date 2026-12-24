/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

/** The points in a game: 0 those of a player, 1 the end, 2 those of the teams, and what belongs to it. */
public record SExBlockUpsetState(List<Integer> numbers) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x099);
        numbers.forEach(out::writeIntLE);
    }
}
