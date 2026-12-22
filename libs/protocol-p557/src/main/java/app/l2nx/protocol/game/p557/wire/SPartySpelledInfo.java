/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/**
 * The icons next to the bars of a member or a summon.
 *
 * @param kind 0 a player, 1 a pet, 2 a servitor
 */
public record SPartySpelledInfo(int kind, int objectId, List<Icon> icons) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xF4);
        out.writeIntLE(kind);
        out.writeIntLE(objectId);
        out.writeIntLE(icons.size());
        for (Icon icon : icons) {
            out.writeIntLE(icon.skillId());
            out.writeShortLE(icon.level());
            out.writeShortLE(icon.subLevel());
            // The number of the abnormal type, which the server does not know.
            out.writeIntLE(0);
            // The largest short says that the real number follows.
            if (icon.secondsLeft() < Short.MAX_VALUE) {
                out.writeShortLE(icon.secondsLeft());
            } else {
                out.writeShortLE(Short.MAX_VALUE);
                out.writeIntLE(icon.secondsLeft());
            }
        }
    }

    /** @param secondsLeft -1 for one that does not run out */
    @Builder(toBuilder = true)
    public record Icon(int skillId, int level, int subLevel, int secondsLeft) {}
}
