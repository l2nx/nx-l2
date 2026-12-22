/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** What the window of the clan and its update have in common, behind the names. */
@Builder(toBuilder = true)
public record PledgeState(
        int crestId,
        int level,
        int castleId,
        int hideoutId,
        int fortId,
        int rank,
        int reputation,
        int allyId,
        String allyName,
        int allyCrestId,
        boolean atWar) {
    void write(ByteBuf out) {
        out.writeIntLE(crestId);
        out.writeIntLE(level);
        out.writeIntLE(castleId);
        out.writeIntLE(0);
        out.writeIntLE(hideoutId);
        out.writeIntLE(fortId);
        out.writeIntLE(rank);
        out.writeIntLE(reputation);
        out.writeIntLE(0);
        out.writeIntLE(0);
        out.writeIntLE(allyId);
        Wire.writeString(out, allyName);
        out.writeIntLE(allyCrestId);
        out.writeIntLE(atWar ? 1 : 0);
        out.writeIntLE(0);
    }
}
