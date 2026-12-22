/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * An NPC that never moves, such as an artefact.
 *
 * @param name {@code null} when the client knows it by the template
 */
@Builder(toBuilder = true)
public record SServerObjectInfo(
        int objectId,
        int npcId,
        String name,
        boolean attackable,
        int x,
        int y,
        int z,
        int heading,
        double collisionRadius,
        double collisionHeight,
        int hp,
        int maxHp)
        implements WirePacket {
    private static final int NPC_ID_OFFSET = 1_000_000;
    private static final int NPC = 1;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x92);
        out.writeIntLE(objectId);
        out.writeIntLE(npcId + NPC_ID_OFFSET);
        Wire.writeString(out, name);
        out.writeIntLE(attackable ? 1 : 0);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(heading);
        out.writeDoubleLE(1.0); // movement multiplier
        out.writeDoubleLE(1.0); // attack speed multiplier
        out.writeDoubleLE(collisionRadius);
        out.writeDoubleLE(collisionHeight);
        out.writeIntLE(hp);
        out.writeIntLE(maxHp);
        out.writeIntLE(NPC);
        out.writeZero(4); // special effects
    }
}
