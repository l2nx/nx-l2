/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** An item that lies on the ground; {@link SDropItem} is the one that falls there now. */
@Builder(toBuilder = true)
public record SSpawnItem(
        int objectId, int itemId, int x, int y, int z, boolean stackable, long count, int enchant, boolean augmented)
        implements WirePacket {
    public static SSpawnItem read(ByteBuf body) {
        return Bodies.parse("SSpawnItem", body, in -> {
            final SSpawnItemBuilder packet = builder()
                    .objectId(in.readIntLE())
                    .itemId(in.readIntLE())
                    .x(in.readIntLE())
                    .y(in.readIntLE())
                    .z(in.readIntLE())
                    .stackable(in.readIntLE() != 0)
                    .count(in.readLongLE());
            in.skipBytes(4);
            packet.enchant(in.readUnsignedByte()).augmented(in.readByte() != 0);
            in.skipBytes(2);
            return packet.build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x05);
        out.writeIntLE(objectId);
        out.writeIntLE(itemId);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(stackable ? 1 : 0);
        out.writeLongLE(count);
        out.writeZero(4);
        out.writeByte(enchant);
        out.writeByte(augmented ? 1 : 0);
        // The soul crystals, which High Five items have not, and a byte of unknown use.
        out.writeZero(2);
    }
}
