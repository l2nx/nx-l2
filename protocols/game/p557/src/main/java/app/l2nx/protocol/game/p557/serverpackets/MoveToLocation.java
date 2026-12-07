/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** A creature starts walking from {@code x, y, z} towards the target; the server computes both heights. */
@Builder(toBuilder = true)
public record MoveToLocation(int objectId, int targetX, int targetY, int targetZ, int x, int y, int z)
        implements GameServerPacket {
    public static MoveToLocation read(ByteBuf body) {
        return Bodies.parse(
                "MoveToLocation",
                body,
                in -> MoveToLocation.builder()
                        .objectId(in.readIntLE())
                        .targetX(in.readIntLE())
                        .targetY(in.readIntLE())
                        .targetZ(in.readIntLE())
                        .x(in.readIntLE())
                        .y(in.readIntLE())
                        .z(in.readIntLE())
                        .build());
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.MOVE_TO_LOCATION.opcode());
        out.writeIntLE(objectId);
        out.writeIntLE(targetX);
        out.writeIntLE(targetY);
        out.writeIntLE(targetZ);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
    }
}
