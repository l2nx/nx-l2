/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** The icons of the own state that are no effects; a level is 0 without its icon. */
@Builder(toBuilder = true)
public record SEtcStatusUpdate(
        int charges,
        int weightPenalty,
        int weaponPenalty,
        int armorPenalty,
        int deathPenalty,
        int souls,
        boolean chatBlocked,
        boolean dangerArea,
        boolean charmOfCourage)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xF9);
        out.writeByte(charges);
        out.writeIntLE(weightPenalty);
        out.writeByte(weaponPenalty);
        out.writeByte(armorPenalty);
        out.writeByte(deathPenalty);
        out.writeByte(souls);
        out.writeByte((chatBlocked ? 1 : 0) | (dangerArea ? 2 : 0) | (charmOfCourage ? 4 : 0));
        // Two kinds of souls High Five does not have.
        out.writeZero(2);
    }
}
