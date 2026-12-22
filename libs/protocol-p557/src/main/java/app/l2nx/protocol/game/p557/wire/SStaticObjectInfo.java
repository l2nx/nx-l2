/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * A door, a map sign or a throne.
 *
 * @param staticId of the client's static data
 * @param type 0 a sign or a throne, 1 a door
 * @param damage 0 whole, 6 destroyed
 */
@Builder(toBuilder = true)
public record SStaticObjectInfo(
        int staticId,
        int objectId,
        int type,
        boolean targetable,
        int meshIndex,
        boolean closed,
        boolean enemy,
        int hp,
        int maxHp,
        boolean showHp,
        int damage)
        implements WirePacket {
    public static SStaticObjectInfo read(ByteBuf body) {
        return Bodies.parse(
                "SStaticObjectInfo",
                body,
                in -> builder()
                        .staticId(in.readIntLE())
                        .objectId(in.readIntLE())
                        .type(in.readIntLE())
                        .targetable(in.readIntLE() != 0)
                        .meshIndex(in.readIntLE())
                        .closed(in.readIntLE() != 0)
                        .enemy(in.readIntLE() != 0)
                        .hp(in.readIntLE())
                        .maxHp(in.readIntLE())
                        .showHp(in.readIntLE() != 0)
                        .damage(in.readIntLE())
                        .build());
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x9F);
        out.writeIntLE(staticId);
        out.writeIntLE(objectId);
        out.writeIntLE(type);
        out.writeIntLE(targetable ? 1 : 0);
        out.writeIntLE(meshIndex);
        out.writeIntLE(closed ? 1 : 0);
        out.writeIntLE(enemy ? 1 : 0);
        out.writeIntLE(hp);
        out.writeIntLE(maxHp);
        out.writeIntLE(showHp ? 1 : 0);
        out.writeIntLE(damage);
    }
}
