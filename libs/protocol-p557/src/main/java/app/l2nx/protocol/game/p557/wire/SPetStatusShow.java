/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** Opens the window of the own pet or servitor. */
public record SPetStatusShow(int objectId, boolean pet) implements WirePacket {
    private static final int SERVITOR = 1;
    private static final int PET = 2;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xB1);
        out.writeIntLE(pet ? PET : SERVITOR);
        out.writeIntLE(objectId);
    }
}
