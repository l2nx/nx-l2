/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** The window of an exchange closes.
 *
 * @param done the items have changed hands
 */
public record STradeDone(boolean done) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x1C);
        out.writeIntLE(done ? 1 : 0);
    }
}
