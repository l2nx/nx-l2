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
package app.l2nx.highfive.scripts.handlers.bypass.npc;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerFreight;
import app.l2nx.highfive.handler.IBypassHandler;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PackageToList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.WareHouseWithdrawalList;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;

/**
 * @author UnAfraid
 */
public class Freight implements IBypassHandler {
    private static final String[] COMMANDS = {"package_withdraw", "package_deposit"};

    @Override
    public boolean onCommand(String command, Player player, Creature target) {
        if (!(target instanceof Npc npc)) {
            return false;
        }

        if (command.equalsIgnoreCase(COMMANDS[0])) {
            final PlayerFreight freight = player.getFreight();
            if (freight != null) {
                if (freight.getSize() > 0) {
                    player.setActiveWarehouse(freight);
                    for (Item i : player.getActiveWarehouse().getItems()) {
                        if (i.isTimeLimitedItem() && (i.getRemainingTime() <= 0)) {
                            player.getActiveWarehouse().destroyItem(ItemProcessType.DESTROY, i, player, null);
                        }
                    }

                    player.sendPacket(new WareHouseWithdrawalList(player, WareHouseWithdrawalList.FREIGHT));
                } else {
                    player.sendPacket(SystemMessageId.YOU_HAVE_NOT_DEPOSITED_ANY_ITEMS_IN_YOUR_WAREHOUSE);
                }
            }
        } else if (command.equalsIgnoreCase(COMMANDS[1])) {
            if (player.getAccountChars().isEmpty()) {
                player.sendPacket(SystemMessageId.THAT_CHARACTER_DOES_NOT_EXIST);
            } else {
                NpcServices.open(player, NpcService.FREIGHT_SEND, npc);
                player.sendPacket(new PackageToList(player.getAccountChars()));
            }
        }

        return false;
    }

    @Override
    public String[] getCommandList() {
        return COMMANDS;
    }
}
