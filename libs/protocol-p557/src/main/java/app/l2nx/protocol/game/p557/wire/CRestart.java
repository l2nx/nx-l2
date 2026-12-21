/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record CRestart() implements WirePacket {
    public static final int OPCODE = 0x57;

    public static final CRestart INSTANCE = new CRestart();

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
    }
}
