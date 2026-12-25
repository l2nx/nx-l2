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
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.PcCafePoints;
import app.l2nx.highfive.managers.PcCafePointsManager;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.util.FormatUtil;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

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
                        if (value > GameSettings.PC_CAFE.get().mostPoints()) {
                            showMenuHtml(activeChar);
                            activeChar.sendSysMessage("You cannot set more than "
                                    + GameSettings.PC_CAFE.get().mostPoints() + " PC points!");
                            return false;
                        }

                        ValueDeed.changes(target);
                        PcCafePoints.set(target, value);
                        target.sendMessage("Admin set your PC Cafe point(s) to " + value + "!");
                        activeChar.sendSysMessage(
                                "You set " + value + " PC Cafe point(s) to player " + target.getName());
                        target.tell(new PcCafePointsShown(value, value, 0));
                        break;
                    }
                    case "increase": {
                        if (PcCafePoints.of(target)
                                == GameSettings.PC_CAFE.get().mostPoints()) {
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
                        if (PcCafePoints.of(target) == 0) {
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

                        final int within = range;
                        final int each = value;
                        final Collection<Player> crowd = within <= 0
                                ? World.getPlayers()
                                : World.getVisibleObjectsInRange(activeChar, Player.class, within);
                        increaseForAll(
                                crowd,
                                each,
                                within > 0,
                                count -> activeChar.sendSysMessage("You increased PC Cafe point(s) of all "
                                        + (within > 0 ? "players (" : "online players (") + count + ")"
                                        + (within > 0 ? " in range " + within : "") + " by " + each + "."));
                        break;
                    }
                }
            }

            showMenuHtml(activeChar);
        }

        return true;
    }

    /** @param named whether the audit names everybody who got it, or only how many did */
    private static void increaseForAll(Collection<Player> crowd, int value, boolean named, IntConsumer done) {
        final Consumer<String> audit = ValueDeed.answerLater();
        final List<String> served = new ArrayList<>();
        final List<String> without = new ArrayList<>();
        Crowd.<Player>each(
                Kind.LOOT,
                crowd,
                player -> {
                    if (player.isOnlineInt() != 1) {
                        return;
                    }
                    if (PcCafePoints.of(player) == Integer.MAX_VALUE) {
                        without.add(player.getName());
                        return;
                    }
                    int points = PcCafePoints.of(player) + value;
                    if (points < 0) {
                        points = Integer.MAX_VALUE;
                    }
                    PcCafePoints.set(player, points);
                    served.add(player.getName());
                    player.sendMessage("Admin increased your PC Cafe point(s) by " + value + "!");
                    player.tell(new PcCafePointsShown(points, value, 0));
                },
                () -> {
                    audit.accept("%d PC cafe points each, to %s, not to %s"
                            .formatted(value, named ? served : served.size() + " players", without));
                    done.accept(served.size());
                });
    }

    private Player getTarget(Player activeChar) {
        final WorldObject target = activeChar.getTarget();
        final Player targetPlayer = target != null ? target.asPlayer() : null;
        return targetPlayer != null ? targetPlayer : activeChar;
    }

    private void showMenuHtml(Player activeChar) {
        final HtmlDialog html = HtmlDialog.ofItem(1);
        final Player target = getTarget(activeChar);
        final int points = PcCafePoints.of(target);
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
