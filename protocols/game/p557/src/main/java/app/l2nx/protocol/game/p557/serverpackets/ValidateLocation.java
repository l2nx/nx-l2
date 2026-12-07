/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record ValidateLocation(int objectId, int x, int y, int z, int heading) implements GameServerPacket {
    public static ValidateLocation read(ByteBuf body) {
        return Bodies.parse("ValidateLocation", body, in -> {
            final ValidateLocation packet = ValidateLocation.builder()
                    .objectId(in.readIntLE())
                    .x(in.readIntLE())
                    .y(in.readIntLE())
                    .z(in.readIntLE())
                    .heading(in.readIntLE())
                    .build();
            in.skipBytes(1);
            return packet;
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.VALIDATE_LOCATION.opcode());
        out.writeIntLE(objectId);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(heading);
        out.writeByte(0);
    }
}
