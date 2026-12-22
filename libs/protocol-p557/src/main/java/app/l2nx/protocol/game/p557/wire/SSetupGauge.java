/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * @param color 0 blue, 1 red, 2 cyan, 3 green
 * @param remaining in milliseconds
 */
@Builder(toBuilder = true)
public record SSetupGauge(int objectId, int color, int remaining, int whole) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x6B);
        out.writeIntLE(objectId);
        out.writeIntLE(color);
        out.writeIntLE(remaining);
        out.writeIntLE(whole);
    }
}
