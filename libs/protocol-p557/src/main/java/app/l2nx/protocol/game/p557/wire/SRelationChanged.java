/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * What one player or summon is to the receiver.
 *
 * @param reputation signed: negative is the player-kill penalty
 */
@Builder(toBuilder = true)
public record SRelationChanged(int objectId, long relation, boolean attackable, int reputation, int pvpFlag)
        implements WirePacket {
    // Another mask announces a list or an entry without the relation.
    private static final int ONE_WHOLE_ENTRY = 0;

    public static SRelationChanged read(ByteBuf body) {
        return Bodies.parse("SRelationChanged", body, in -> {
            in.skipBytes(1);
            return builder()
                    .objectId(in.readIntLE())
                    .relation(in.readLongLE())
                    .attackable(in.readByte() != 0)
                    .reputation(in.readIntLE())
                    .pvpFlag(in.readUnsignedByte())
                    .build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xCE);
        out.writeByte(ONE_WHOLE_ENTRY);
        out.writeIntLE(objectId);
        out.writeLongLE(relation);
        out.writeByte(attackable ? 1 : 0);
        out.writeIntLE(reputation);
        out.writeByte(pvpFlag);
    }
}
