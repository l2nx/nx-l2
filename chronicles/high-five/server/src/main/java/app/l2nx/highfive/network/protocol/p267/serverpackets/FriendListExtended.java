/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.highfive.friend.view.FriendView;
import app.l2nx.highfive.mail.view.MailFriendsShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

/** The friends to choose from when a mail is written. */
@RequiredArgsConstructor
public class FriendListExtended extends ServerPacket {
    private final MailFriendsShown event;

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.FRIEND_LIST.writeId(this, buffer);
        buffer.writeInt(event.friends().size());
        for (FriendView friend : event.friends()) {
            buffer.writeInt(friend.handle());
            buffer.writeString(friend.name());
            buffer.writeInt(friend.online());
            buffer.writeInt(friend.online() ? friend.handle() : 0);
            buffer.writeInt(friend.classId());
            buffer.writeInt(friend.level());
        }
    }
}
