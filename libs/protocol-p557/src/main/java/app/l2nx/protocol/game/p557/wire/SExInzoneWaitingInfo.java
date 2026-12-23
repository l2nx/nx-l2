/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

/**
 * How long each reflection stays closed to the character. No real client confirms it.
 *
 * @param currentTemplateId {@link #NONE} outside of any
 */
public record SExInzoneWaitingInfo(boolean openWindow, int currentTemplateId, List<Lock> locks) implements WirePacket {
    public static final int NONE = -1;

    public SExInzoneWaitingInfo {
        locks = List.copyOf(locks);
    }

    public record Lock(int templateId, int secondsLeft) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x121);
        out.writeByte(openWindow ? 1 : 0);
        out.writeIntLE(currentTemplateId);
        out.writeIntLE(locks.size());
        for (Lock lock : locks) {
            out.writeIntLE(lock.templateId());
            out.writeIntLE(lock.secondsLeft());
        }
    }
}
