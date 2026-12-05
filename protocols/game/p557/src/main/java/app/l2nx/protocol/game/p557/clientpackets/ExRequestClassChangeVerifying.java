/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record ExRequestClassChangeVerifying(int classId) implements GameClientPacket {
    public static ExRequestClassChangeVerifying decode(ByteBuf body) {
        return Bodies.parse(
                "ExRequestClassChangeVerifying", body, in -> new ExRequestClassChangeVerifying(in.readIntLE()));
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_REQUEST_CLASS_CHANGE_VERIFYING.write(out);
        out.writeIntLE(classId);
    }
}
