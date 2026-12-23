/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.clan.ClanWindows;
import app.l2nx.highfive.clan.view.ClanInspected;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.henna.Hennas;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GMHennaInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GMViewCharacterInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GMViewItemList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GMViewSkillInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GMViewWarehouseWithdrawList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GmViewQuestInfo;

/**
 * @version $Revision: 1.1.2.2.2.2 $ $Date: 2005/03/27 15:29:30 $
 */
public class RequestGMCommand extends ClientPacket {
    private String targetName;
    private int command;

    @Override
    protected void readImpl() {
        targetName = readString();
        command = readInt();
        // _unknown = readInt();
    }

    @Override
    protected void runImpl() {
        // Prevent non GM or low level GMs from vieweing player stuff.
        final GameClient client = getClient();
        if (!client.getPlayer().isGM() || !client.getPlayer().getAccessLevel().allowAltG()) {
            return;
        }

        final Player player = World.getPlayer(targetName);
        final Clan clan = ClanTable.getInstance().getClanByName(targetName);

        // player name was incorrect?
        if ((player == null) && ((clan == null) || (command != 6))) {
            return;
        }

        switch (command) {
            case 1: // player status
            {
                client.sendPacket(new GMViewCharacterInfo(player));
                client.sendPacket(new GMHennaInfo(Hennas.getInstance().shown(player)));
                break;
            }
            case 2: // player clan
            {
                if ((player != null) && (player.getClan() != null)) {
                    client.getPlayer()
                            .tell(new ClanInspected(player.getName(), ClanWindows.windowOf(player.getClan())));
                }
                break;
            }
            case 3: // player skills
            {
                client.sendPacket(new GMViewSkillInfo(player));
                break;
            }
            case 4: // player quests
            {
                client.sendPacket(new GmViewQuestInfo(player));
                break;
            }
            case 5: // player inventory
            {
                client.sendPacket(new GMViewItemList(player));
                client.sendPacket(new GMHennaInfo(Hennas.getInstance().shown(player)));
                break;
            }
            case 6: // player warehouse
            {
                // GM warehouse view to be implemented.
                if (player != null) {
                    client.sendPacket(new GMViewWarehouseWithdrawList(player));
                    // clan warehouse
                } else {
                    client.sendPacket(new GMViewWarehouseWithdrawList(clan));
                }
                break;
            }
        }
    }
}
