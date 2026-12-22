/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** The window of the own pet or servitor closes. */
public record SPetDelete(boolean pet, int objectId) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xB7);
        out.writeIntLE(pet ? SPetInfo.PET : SPetInfo.SERVITOR);
        out.writeIntLE(objectId);
    }
}
