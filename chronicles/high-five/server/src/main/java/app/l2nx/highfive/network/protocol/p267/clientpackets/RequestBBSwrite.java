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
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.util.PacketLimit;
import org.apache.commons.lang3.StringUtils;

/**
 * RequestBBSwrite client packet implementation.
 * @author -Wooden-
 */
public class RequestBBSwrite extends ClientPacket {
    private static final int LOGGED_WRITE_LENGTH = 100;

    private String url;
    private String arg1;
    private String arg2;
    private String arg3;
    private String arg4;
    private String arg5;

    @Override
    protected void readImpl() {
        url = readString();
        arg1 = readString();
        arg2 = readString();
        arg3 = readString();
        arg4 = readString();
        arg5 = readString();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        // Before the form check, so a flood of forged writes is throttled before it is logged.
        if (!getClient().getFloodProtectors().admits(PacketLimit.FOLLOW_LINK)) {
            return;
        }

        // The board handlers trust the fixed arguments of their forms, so a write runs only as the server issued it.
        if (!DialogWindows.admitsForm(player, url, arg1, arg2, arg3, arg4, arg5)) {
            // Only the command: the arguments of a write that matches no form cannot be told from the player's text,
            // and control characters would forge log lines.
            warn(
                    "{} sent a community board write the server did not issue: [{}]",
                    player,
                    StringUtils.abbreviate(url.replaceAll("\\p{Cntrl}", "?"), LOGGED_WRITE_LENGTH));
            return;
        }

        CommunityBoardHandler.getInstance().handleWriteCommand(player, url, arg1, arg2, arg3, arg4, arg5);
    }
}
