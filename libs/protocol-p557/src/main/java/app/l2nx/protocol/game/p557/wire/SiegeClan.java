/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * A clan in the lists of a siege.
 *
 * @param standing of a defender, {@code null} in the list of the attackers, which has no such field
 */
@Builder(toBuilder = true)
public record SiegeClan(
        int clanId,
        String name,
        String leader,
        int crestId,
        Integer standing,
        int allianceId,
        String allianceName,
        int allianceCrestId) {
    void write(ByteBuf out) {
        out.writeIntLE(clanId);
        Wire.writeString(out, name);
        Wire.writeString(out, leader);
        out.writeIntLE(crestId);
        out.writeIntLE(0); // when it was registered
        if (standing != null) {
            out.writeIntLE(standing);
        }
        out.writeIntLE(allianceId);
        Wire.writeString(out, allianceName);
        Wire.writeString(out, null); // the leader of the alliance
        out.writeIntLE(allianceCrestId);
    }
}
