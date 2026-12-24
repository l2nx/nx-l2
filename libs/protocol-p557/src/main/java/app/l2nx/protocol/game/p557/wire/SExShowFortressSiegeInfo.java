/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** @param taken how many of the barracks are, {@code null} when that is not known */
public record SExShowFortressSiegeInfo(int fortressId, int barracks, Integer taken) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x017);
        out.writeIntLE(fortressId);
        out.writeIntLE(barracks);
        if (taken == null) {
            out.writeZero(barracks * Integer.BYTES);
        } else {
            out.writeIntLE(taken);
        }
    }
}
