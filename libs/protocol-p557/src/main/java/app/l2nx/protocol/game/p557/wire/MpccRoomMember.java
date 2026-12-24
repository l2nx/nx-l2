/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * A member of the matching room of a command channel. The order of the fields: that of High Five, no real client confirms it.
 *
 * @param standing 3 leads the channel, 4 a party of it, 5 a party without a channel, 6 is alone
 */
@Builder(toBuilder = true)
public record MpccRoomMember(int objectId, String name, int level, int classId, int region, int standing) {
    void write(ByteBuf out) {
        out.writeIntLE(objectId);
        Wire.writeString(out, name);
        out.writeIntLE(level);
        out.writeIntLE(classId);
        out.writeIntLE(region);
        out.writeIntLE(standing);
    }
}
