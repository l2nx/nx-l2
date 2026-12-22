/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;

/** The points of a war are left at zero: the server counts none. */
public record SExViewPledgeWarlist(int tab, List<War> wars) implements WirePacket {
    public static final int DECLARED = 0;
    public static final int DECLARED_AGAINST = 1;
    public static final int MUTUAL = 2;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x040);
        out.writeIntLE(tab);
        out.writeIntLE(wars.size());
        for (War war : wars) {
            Wire.writeString(out, war.clanName());
            out.writeIntLE(war.state());
            // Seconds, points, their difference and the kills still missing.
            out.writeZero(4 * Integer.BYTES);
        }
    }

    public record War(String clanName, int state) {}
}
