/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** @param difficulty 0 beginner, 1 normal, 2 upper */
@Builder(toBuilder = true)
public record SExFishingStartCombat(
        int objectId, int secondsLeft, int health, boolean struggling, int difficulty, boolean deceptive)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x027);
        out.writeIntLE(objectId);
        out.writeIntLE(secondsLeft);
        out.writeIntLE(health);
        out.writeByte(struggling ? 1 : 0);
        out.writeByte(difficulty);
        out.writeByte(deceptive ? 1 : 0);
    }
}
