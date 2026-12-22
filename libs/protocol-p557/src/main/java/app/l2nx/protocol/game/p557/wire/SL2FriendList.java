/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

public record SL2FriendList(List<Friend> friends) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x75);
        out.writeIntLE(friends.size());
        for (Friend friend : friends) {
            out.writeIntLE(friend.objectId());
            Wire.writeString(out, friend.name());
            out.writeIntLE(friend.online() ? 1 : 0);
            out.writeIntLE(friend.online() ? friend.objectId() : 0);
            out.writeIntLE(friend.level());
            out.writeIntLE(friend.classId());
            // The length of a memo, which the server does not keep.
            out.writeShortLE(0);
        }
    }

    @Builder(toBuilder = true)
    public record Friend(int objectId, String name, boolean online, int level, int classId) {}
}
