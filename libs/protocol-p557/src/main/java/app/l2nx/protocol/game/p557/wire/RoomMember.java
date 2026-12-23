/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/**
 * A member of a party matching room.
 *
 * @param standing 0 a guest, 1 the owner, 2 in the party of the owner
 * @param locked the reflections the member may not enter yet
 */
@Builder(toBuilder = true)
public record RoomMember(
        int objectId, String name, int classId, int level, int region, int standing, List<Integer> locked) {
    public RoomMember {
        locked = List.copyOf(locked);
    }

    void write(ByteBuf out) {
        out.writeIntLE(objectId);
        Wire.writeString(out, name);
        out.writeIntLE(classId);
        out.writeIntLE(level);
        out.writeIntLE(region);
        out.writeIntLE(standing);
        out.writeIntLE(locked.size());
        locked.forEach(out::writeIntLE);
    }
}
