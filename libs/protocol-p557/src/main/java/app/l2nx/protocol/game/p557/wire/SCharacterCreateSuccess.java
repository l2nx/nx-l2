/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record SCharacterCreateSuccess() implements WirePacket {
    public static final SCharacterCreateSuccess INSTANCE = new SCharacterCreateSuccess();

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x0F);
        out.writeIntLE(1);
    }
}
