/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** Times are in seconds. */
@Builder(toBuilder = true)
public record SExShowDominionRegistry(
        int dominionId,
        String ownerName,
        String leaderName,
        String allyName,
        int clans,
        int mercenaries,
        int start,
        int now,
        boolean clanRegistered,
        boolean playerRegistered,
        List<Dominion> dominions)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x091);
        out.writeIntLE(dominionId);
        Wire.writeString(out, ownerName);
        Wire.writeString(out, leaderName);
        Wire.writeString(out, allyName);
        out.writeIntLE(clans);
        out.writeIntLE(mercenaries);
        out.writeIntLE(start);
        out.writeIntLE(now);
        out.writeIntLE(clanRegistered ? 1 : 0);
        out.writeIntLE(playerRegistered ? 1 : 0);
        out.writeIntLE(1);
        out.writeIntLE(dominions.size());
        for (Dominion dominion : dominions) {
            out.writeIntLE(dominion.id());
            out.writeIntLE(dominion.wards().size());
            dominion.wards().forEach(out::writeIntLE);
        }
    }

    public record Dominion(int id, List<Integer> wards) {}
}
