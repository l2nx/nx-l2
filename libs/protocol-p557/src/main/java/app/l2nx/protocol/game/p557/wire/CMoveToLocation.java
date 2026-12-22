/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** @param mouse whether the player clicked; otherwise the cursor keys */
@Builder(toBuilder = true)
public record CMoveToLocation(
        int targetX, int targetY, int targetZ, int originX, int originY, int originZ, boolean mouse)
        implements WirePacket {
    public static final int OPCODE = 0x0F;

    public static CMoveToLocation decode(ByteBuf body) {
        return Bodies.parse(
                "CMoveToLocation",
                body,
                in -> builder()
                        .targetX(in.readIntLE())
                        .targetY(in.readIntLE())
                        .targetZ(in.readIntLE())
                        .originX(in.readIntLE())
                        .originY(in.readIntLE())
                        .originZ(in.readIntLE())
                        .mouse(in.readIntLE() == 1)
                        .build());
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(targetX);
        out.writeIntLE(targetY);
        out.writeIntLE(targetZ);
        out.writeIntLE(originX);
        out.writeIntLE(originY);
        out.writeIntLE(originZ);
        out.writeIntLE(mouse ? 1 : 0);
    }
}
