/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/**
 * The window that asks a clan whose side it takes.
 *
 * @param ownerId 0 for nobody, then without names
 * @param now in seconds, as the other times
 * @param date 0 while the lord may still choose it
 */
@Builder(toBuilder = true)
public record SCastleSiegeInfo(
        int residenceId,
        boolean lord,
        int ownerId,
        String ownerName,
        String ownerLeader,
        int allianceId,
        String allianceName,
        int now,
        int date,
        List<Integer> choices)
        implements WirePacket {
    public SCastleSiegeInfo {
        choices = List.copyOf(choices);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xC9);
        out.writeIntLE(residenceId);
        out.writeIntLE(lord ? 1 : 0);
        out.writeIntLE(ownerId);
        Wire.writeString(out, ownerName);
        Wire.writeString(out, ownerLeader);
        out.writeIntLE(allianceId);
        Wire.writeString(out, allianceName);
        out.writeIntLE(now);
        out.writeIntLE(date);
        out.writeIntLE(choices.size());
        choices.forEach(out::writeIntLE);
    }
}
