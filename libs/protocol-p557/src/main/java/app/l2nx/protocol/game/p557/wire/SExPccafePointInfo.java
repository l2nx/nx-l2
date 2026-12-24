/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record SExPccafePointInfo(int points, int change, int time) implements WirePacket {
    private static final int PERIOD_OF_GAIN = 1;
    private static final int HOURS_LEFT = 42;
    private static final int YELLOW = 0;
    private static final int BLACK = 3;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x032);
        out.writeIntLE(points);
        out.writeIntLE(change);
        out.writeByte(PERIOD_OF_GAIN);
        out.writeIntLE(HOURS_LEFT);
        out.writeByte(change < 0 ? BLACK : YELLOW);
        out.writeIntLE(time);
    }
}
