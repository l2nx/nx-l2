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
package app.l2nx.highfive.scripts.handlers.bypass.npc;

import app.l2nx.highfive.config.custom.WarehouseSortingConfig;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.ClanHallManager;
import app.l2nx.highfive.entity.actor.instance.Warehouse;
import app.l2nx.highfive.handler.IBypassHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.network.enums.WarehouseListType;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SortedWareHouseWithdrawalList;
import app.l2nx.highfive.warehouse.WarehouseKind;
import app.l2nx.highfive.warehouse.Warehouses;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class ClanWarehouse implements IBypassHandler {
    private static final String[] COMMANDS = {"withdrawc", "withdrawsortedc", "depositc"};

    @Override
    public boolean onCommand(String command, Player player, Creature target) {
        if (!(target instanceof Warehouse) && !(target instanceof ClanHallManager)) {
            return false;
        }

        try {
            if (command.toLowerCase().startsWith(COMMANDS[0])) // WithdrawC
            {
                if (WarehouseSortingConfig.ENABLE_WAREHOUSESORTING_CLAN) {
                    final HtmlDialog msg = new HtmlDialog(target.asNpc().getObjectId());
                    msg.setFile(player, "data/html/mods/WhSortedC.htm");
                    msg.replace("%objectId%", String.valueOf(target.asNpc().getObjectId()));
                    player.showHtml(msg);
                } else {
                    showWithdrawWindow(player, null, (byte) 0);
                }

                return true;
            } else if (command.toLowerCase().startsWith(COMMANDS[1])) // WithdrawSortedC
            {
                final String[] param = command.split(" ");
                if (param.length > 2) {
                    showWithdrawWindow(
                            player,
                            WarehouseListType.valueOf(param[1]),
                            SortedWareHouseWithdrawalList.getOrder(param[2]));
                } else if (param.length > 1) {
                    showWithdrawWindow(player, WarehouseListType.valueOf(param[1]), SortedWareHouseWithdrawalList.A2Z);
                } else {
                    showWithdrawWindow(player, WarehouseListType.ALL, SortedWareHouseWithdrawalList.A2Z);
                }

                return true;
            } else if (command.toLowerCase().startsWith(COMMANDS[2])) // DepositC
            {
                Warehouses.showDeposit(player, WarehouseKind.CLAN);
                return true;
            }

            return false;
        } catch (Exception e) {
            log.warn("Bypass failed", e);
        }

        return false;
    }

    private static void showWithdrawWindow(Player player, WarehouseListType itemtype, byte sortorder) {
        if (itemtype == null) {
            Warehouses.showWithdrawal(player, WarehouseKind.CLAN);
        } else if (Warehouses.openForWithdrawal(player, WarehouseKind.CLAN)) {
            player.sendPacket(new SortedWareHouseWithdrawalList(player, WarehouseKind.CLAN, itemtype, sortorder));
        }
    }

    @Override
    public String[] getCommandList() {
        return COMMANDS;
    }
}
