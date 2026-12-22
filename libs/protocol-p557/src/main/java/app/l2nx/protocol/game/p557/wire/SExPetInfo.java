/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/**
 * A pet or a servitor of somebody else.
 *
 * @param appears the client has not had it in view, against a change of one it shows
 */
public record SExPetInfo(SNpcInfo looks, boolean appears) implements WirePacket {
    private static final int CHANGED = 1;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x161);
        looks.writeWithArrival(out, looks.summoned() ? SNpcInfo.SUMMON_ANIMATION : appears ? 0 : CHANGED);
    }
}
