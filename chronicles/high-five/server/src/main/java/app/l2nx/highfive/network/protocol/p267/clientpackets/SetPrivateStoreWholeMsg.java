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

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPrivateStoreSetWholeMsg;
import app.l2nx.highfive.trade.StoreLists;

/**
 * @author KenM
 */
public class SetPrivateStoreWholeMsg extends ClientPacket {
    private static final int MAX_MSG_LENGTH = 29;

    private String msg;

    @Override
    protected void readImpl() {
        msg = readString();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if ((msg != null) && (msg.length() > MAX_MSG_LENGTH)) {
            PunishmentManager.handleIllegalPlayerAction(
                    player, player + " tried to overflow private store whole message", GeneralConfig.DEFAULT_PUNISH);
            return;
        }

        StoreLists.sellListOf(player).setTitle(msg);
        player.sendPacket(new ExPrivateStoreSetWholeMsg(player));
    }
}
