/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** The skill the client asked for is learned. */
public record SAcquireSkillDone() implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x94);
    }
}
