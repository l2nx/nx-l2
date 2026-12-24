/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** Opens the window that rates a consultation. */
public enum SPetitionVote implements WirePacket {
    INSTANCE;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFC);
    }
}
