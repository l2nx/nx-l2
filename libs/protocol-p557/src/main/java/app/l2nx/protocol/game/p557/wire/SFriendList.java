/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import app.l2nx.protocol.game.p557.wire.SL2FriendList.Friend;
import io.netty.buffer.ByteBuf;
import java.util.List;

public record SFriendList(List<Friend> friends) implements WirePacket {
    public SFriendList {
        friends = List.copyOf(friends);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x58);
        out.writeIntLE(friends.size());
        for (Friend friend : friends) {
            out.writeIntLE(friend.objectId());
            Wire.writeString(out, friend.name());
            out.writeIntLE(friend.online() ? 1 : 0);
            out.writeIntLE(friend.online() ? friend.objectId() : 0);
            out.writeIntLE(friend.classId());
            out.writeIntLE(friend.level());
        }
    }
}
