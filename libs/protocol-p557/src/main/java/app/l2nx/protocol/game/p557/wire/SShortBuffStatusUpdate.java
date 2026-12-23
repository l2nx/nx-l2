/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/**
 * The layout is that of a reference server, no client has confirmed it.
 *
 * @param icon {@code null} for none
 */
public record SShortBuffStatusUpdate(AbnormalIcon icon) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFA);
        out.writeIntLE(icon == null ? 0 : icon.skillId());
        out.writeShortLE(icon == null ? 0 : icon.level());
        out.writeShortLE(icon == null ? 0 : icon.subLevel());
        out.writeIntLE(icon == null ? 0 : icon.secondsLeft());
    }
}
