/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record SShowTutorialMark(int number) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xA7);
        // The kind of the mark, of unknown meaning.
        out.writeByte(0);
        out.writeIntLE(number);
    }
}
