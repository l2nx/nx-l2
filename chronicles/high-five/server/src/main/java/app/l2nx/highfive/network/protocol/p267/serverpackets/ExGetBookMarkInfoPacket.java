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

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.teleport.view.Bookmark;
import app.l2nx.network.codec.PacketWriter;
import java.util.List;

public class ExGetBookMarkInfoPacket extends ServerPacket {
    private final int slots;
    private final List<Bookmark> bookmarks;

    public ExGetBookMarkInfoPacket(int slots, List<Bookmark> bookmarks) {
        this.slots = slots;
        this.bookmarks = bookmarks;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_GET_BOOKMARK_INFO.writeId(this, buffer);
        buffer.writeInt(0);
        buffer.writeInt(slots);
        buffer.writeInt(bookmarks.size());
        for (Bookmark bookmark : bookmarks) {
            buffer.writeInt(bookmark.id());
            buffer.writeInt(bookmark.x());
            buffer.writeInt(bookmark.y());
            buffer.writeInt(bookmark.z());
            buffer.writeString(bookmark.name());
            buffer.writeInt(bookmark.icon());
            buffer.writeString(bookmark.tag());
        }
    }
}
