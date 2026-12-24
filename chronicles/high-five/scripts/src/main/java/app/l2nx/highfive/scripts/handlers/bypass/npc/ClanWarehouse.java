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
import app.l2nx.highfive.warehouse.SortedWarehouses;
import app.l2nx.highfive.warehouse.WarehouseKind;
import app.l2nx.highfive.warehouse.Warehouses;
import java.util.Locale;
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
            if (command.toLowerCase(Locale.ROOT).startsWith(COMMANDS[0])) // WithdrawC
            {
                if (WarehouseSortingConfig.ENABLE_WAREHOUSESORTING_CLAN) {
                    final HtmlDialog msg = new HtmlDialog(target.asNpc().getObjectId());
                    msg.setFile(player, "data/html/mods/WhSortedC.htm");
                    msg.replace("%objectId%", String.valueOf(target.asNpc().getObjectId()));
                    player.showHtml(msg);
                } else {
                    Warehouses.showWithdrawal(player, WarehouseKind.CLAN);
                }

                return true;
            } else if (command.toLowerCase(Locale.ROOT).startsWith(COMMANDS[1])) // WithdrawSortedC
            {
                SortedWarehouses.show(player, WarehouseKind.CLAN, command);
                return true;
            } else if (command.toLowerCase(Locale.ROOT).startsWith(COMMANDS[2])) // DepositC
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

    @Override
    public String[] getCommandList() {
        return COMMANDS;
    }
}
