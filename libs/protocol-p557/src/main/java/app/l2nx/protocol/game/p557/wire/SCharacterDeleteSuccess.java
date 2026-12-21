/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record SCharacterDeleteSuccess() implements WirePacket {
    public static final SCharacterDeleteSuccess INSTANCE = new SCharacterDeleteSuccess();

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x1D);
    }
}
