/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** @param bonusState 1 while the time is paused, else 0 */
@Builder(toBuilder = true)
public record SExVoteSystemInfo(int leftToGive, int received, int bonusSeconds, int bonusPercent, int bonusState)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0CD);
        out.writeIntLE(leftToGive);
        out.writeIntLE(received);
        out.writeIntLE(bonusSeconds);
        out.writeIntLE(bonusPercent);
        out.writeIntLE(bonusState);
    }
}
