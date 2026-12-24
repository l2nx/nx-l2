/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record SDayTime(boolean night) implements WirePacket {
    private static final int SUNRISE = 0x12;
    private static final int SUNSET = 0x13;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(night ? SUNSET : SUNRISE);
    }
}
