/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** @param privileges only behind action 2, which sets them */
public record CManagePledgePower(int rank, int action, int privileges) implements WirePacket {
    public static final int OPCODE = 0xCC;
    public static final int SHOW = 1;
    public static final int SET = 2;

    public static CManagePledgePower decode(ByteBuf body) {
        return Bodies.parse("CManagePledgePower", body, in -> {
            final int rank = in.readIntLE();
            final int action = in.readIntLE();
            return new CManagePledgePower(rank, action, action == SET ? in.readIntLE() : 0);
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(rank);
        out.writeIntLE(action);
        if (action == SET) {
            out.writeIntLE(privileges);
        }
    }
}
