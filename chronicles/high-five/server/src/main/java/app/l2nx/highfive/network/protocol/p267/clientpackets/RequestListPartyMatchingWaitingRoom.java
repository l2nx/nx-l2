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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExListPartyMatchingWaitingRoom;
import app.l2nx.highfive.util.PacketLimit;

/**
 * @author Gnacik
 */
public class RequestListPartyMatchingWaitingRoom extends ClientPacket {
    private int page;
    private int minLevel;
    private int maxLevel;
    private int mode; // 1 - waitlist 0 - room waitlist

    @Override
    protected void readImpl() {
        page = readInt();
        minLevel = readInt();
        maxLevel = readInt();
        mode = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (!getClient().getFloodProtectors().admits(PacketLimit.COSTLY_READ)) {
            return;
        }

        player.sendPacket(new ExListPartyMatchingWaitingRoom(player, page, minLevel, maxLevel, mode));
    }
}
