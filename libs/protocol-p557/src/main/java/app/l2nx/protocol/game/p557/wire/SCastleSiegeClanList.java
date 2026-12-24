/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

/** The clans of one side of a siege: two packets of the same form. */
public record SCastleSiegeClanList(int opcode, int residenceId, List<SiegeClan> clans) implements WirePacket {
    public static final int ATTACKERS = 0xCA;
    public static final int DEFENDERS = 0xCB;

    public SCastleSiegeClanList {
        clans = List.copyOf(clans);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(opcode);
        out.writeIntLE(residenceId);
        out.writeIntLE(0);
        out.writeIntLE(1);
        out.writeIntLE(0);
        out.writeIntLE(clans.size());
        out.writeIntLE(clans.size());
        clans.forEach(clan -> clan.write(out));
    }
}
