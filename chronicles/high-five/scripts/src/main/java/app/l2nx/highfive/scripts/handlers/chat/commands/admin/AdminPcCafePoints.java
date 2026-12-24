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
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import app.l2nx.highfive.admin.ValueDeed;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.character.view.PcCafePointsShown;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.PcCafePointsManager;
import app.l2nx.highfive.util.FormatUtil;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.StringTokenizer;

/**
 * Admin PC Points manage admin commands.
 */
public class AdminPcCafePoints implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {
        "admin_pccafepoints",
    };

    @Override
    public boolean onCommand(String command, Player activeChar) {
        final StringTokenizer st = new StringTokenizer(command, " ");
        final String actualCommand = st.nextToken();
        if (actualCommand.equals("admin_pccafepoints")) {
            if (st.hasMoreTokens()) {
                final String action = st.nextToken();
                final Player target = getTarget(activeChar);
                if ((target == null) || !st.hasMoreTokens()) {
                    return false;
                }

                int value = 0;
                try {
                    value = Integer.parseInt(st.nextToken());
                } catch (Exception e) {
                    showMenuHtml(activeChar);
                    activeChar.sendSysMessage("Invalid Value!");
                    return false;
                }
                if (value < 0) {
                    showMenuHtml(activeChar);
                    activeChar.sendSysMessage("The number of points must not be negative.");
                    return false;
                }

                switch (action) {
                    case "set": {
                        if (value > PremiumSystemConfig.PC_CAFE_MAX_POINTS) {
                            showMenuHtml(activeChar);
                            activeChar.sendSysMessage("You cannot set more than "
                                    + PremiumSystemConfig.PC_CAFE_MAX_POINTS + " PC points!");
                            return false;
                        }

                        ValueDeed.changes(target);
                        target.setPcCafePoints(value);
                        target.sendMessage("Admin set your PC Cafe point(s) to " + value + "!");
                        activeChar.sendSysMessage(
                                "You set " + value + " PC Cafe point(s) to player " + target.getName());
                        target.tell(new PcCafePointsShown(value, value, 0));
                        break;
                    }
                    case "increase": {
                        if (target.getPcCafePoints() == PremiumSystemConfig.PC_CAFE_MAX_POINTS) {
                            showMenuHtml(activeChar);
                            activeChar.sendMessage(target.getName() + " already have max count of PC points!");
                            return false;
                        }

                        target.sendMessage("Admin increased your PC Cafe point(s) by " + value + "!");
                        activeChar.sendSysMessage(
                                "You increased PC Cafe point(s) of " + target.getName() + " by " + value);
                        ValueDeed.changes(target);
                        PcCafePointsManager.change(target, value);
                        break;
                    }
                    case "decrease": {
                        if (target.getPcCafePoints() == 0) {
                            showMenuHtml(activeChar);
                            activeChar.sendMessage(target.getName() + " already have min count of PC points!");
                            return false;
                        }

                        target.sendMessage("Admin decreased your PC Cafe point(s) by " + value + "!");
                        activeChar.sendSysMessage(
                                "You decreased PC Cafe point(s) of " + target.getName() + " by " + value);
                        ValueDeed.changes(target);
                        PcCafePointsManager.change(target, -value);
                        break;
                    }
                    case "rewardOnline": {
                        int range = 0;
                        try {
                            range = Integer.parseInt(st.nextToken());
                        } catch (Exception e) {
                        }

                        if (range <= 0) {
                            final int count = increaseForAll(World.getPlayers(), value, false);
                            activeChar.sendSysMessage("You increased PC Cafe point(s) of all online players (" + count
                                    + ") by " + value + ".");
                        } else if (range > 0) {
                            final int count = increaseForAll(
                                    World.getVisibleObjectsInRange(activeChar, Player.class, range), value, true);
                            activeChar.sendSysMessage("You increased PC Cafe point(s) of all players (" + count
                                    + ") in range " + range + " by " + value + ".");
                        }
                        break;
                    }
                }
            }

            showMenuHtml(activeChar);
        }

        return true;
    }

    /** @param named whether the audit names everybody who got it, or only how many did */
    private int increaseForAll(Collection<Player> playerList, int value, boolean named) {
        final List<String> served = new ArrayList<>();
        final List<String> without = new ArrayList<>();
        try {
            for (Player temp : playerList) {
                if ((temp != null) && (temp.isOnlineInt() == 1)) {
                    if (temp.getPcCafePoints() == Integer.MAX_VALUE) {
                        without.add(temp.getName());
                        continue;
                    }

                    int pcCafeCount = Math.min(temp.getPcCafePoints() + value, Integer.MAX_VALUE);
                    if (pcCafeCount < 0) {
                        pcCafeCount = Integer.MAX_VALUE;
                    }

                    temp.setPcCafePoints(pcCafeCount);
                    served.add(temp.getName());
                    temp.sendMessage("Admin increased your PC Cafe point(s) by " + value + "!");
                    temp.tell(new PcCafePointsShown(pcCafeCount, value, 0));
                }
            }
        } finally {
            // Also for a gift that breaks off in the middle.
            ValueDeed.add("%d PC cafe points each, to %s, not to %s"
                    .formatted(value, named ? served : served.size() + " players", without));
        }

        return served.size();
    }

    private Player getTarget(Player activeChar) {
        final WorldObject target = activeChar.getTarget();
        final Player targetPlayer = target != null ? target.asPlayer() : null;
        return targetPlayer != null ? targetPlayer : activeChar;
    }

    private void showMenuHtml(Player activeChar) {
        final HtmlDialog html = HtmlDialog.ofItem(1);
        final Player target = getTarget(activeChar);
        final int points = target.getPcCafePoints();
        html.setHtml(HtmCache.getInstance().getHtm(activeChar, "data/html/admin/pccafe.htm"));
        html.replace("%points%", FormatUtil.formatAdena(points));
        html.replace("%targetName%", target.getName());
        activeChar.showHtml(html);
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    @Override
    public Set<String> valueCommands() {
        return Set.of(ADMIN_COMMANDS);
    }
}
