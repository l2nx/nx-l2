/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * @param outcome 0 none, 1 the fish is hurt, 2 it is healed
 * @param action 0 none, 1 pumping, 2 reeling
 */
@Builder(toBuilder = true)
public record SExFishingHpRegen(
        int objectId,
        int secondsLeft,
        int health,
        boolean struggling,
        int outcome,
        int action,
        int penalty,
        boolean deceptive)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x028);
        out.writeIntLE(objectId);
        out.writeIntLE(secondsLeft);
        out.writeIntLE(health);
        out.writeByte(struggling ? 1 : 0);
        out.writeByte(outcome);
        out.writeByte(action);
        out.writeIntLE(penalty);
        out.writeByte(deceptive ? 1 : 0);
    }
}
