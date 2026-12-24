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
import app.l2nx.highfive.clan.Alliances;
import app.l2nx.highfive.clan.ClanDissolution;
import app.l2nx.highfive.clan.ClanFounding;
import app.l2nx.highfive.clan.ClanGrowth;
import app.l2nx.highfive.clan.ClanWindows;
import app.l2nx.highfive.clan.view.ClanInspected;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.function.Consumer;

/**
 * <b>Pledge Manipulation:</b><br>
 * <li>With target in a character without clan:<br>
 * //pledge create clanname
 * <li>With target in a clan leader:<br>
 * //pledge info<br>
 * //pledge dismiss<br>
 * //pledge setlevel level<br>
 * //pledge ally alliancename<br>
 * //pledge rep reputation_points
 */
public class AdminPledge implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {"admin_pledge"};

    private static final int MAX_CLAN_LEVEL = 11;
    private static final int REP_POINTS_REWARD_LEVEL = 5;

    @Override
    public boolean onCommand(String command, Player activeChar) {
        final StringTokenizer st = new StringTokenizer(command);
        final String cmd = st.nextToken();
        if (cmd == null) {
            return false;
        }

        switch (cmd) {
            case "admin_pledge": {
                final WorldObject target = activeChar.getTarget();
                Player player = null;
                if (target instanceof Player) {
                    player = target.asPlayer();
                } else {
                    player = activeChar;
                }

                final String name = player.getName();
                String action = null;
                String parameter = null;
                if (st.hasMoreTokens()) {
                    action = st.nextToken(); // create|info|dismiss|setlevel|ally|rep
                }

                if (action == null) {
                    activeChar.sendSysMessage("Not allowed Action on Clan");
                    showMainPage(activeChar);
                    return false;
                }

                if (!action.equals("create") && !player.isClanLeader()) {
                    activeChar.tell(MessageShown.builder(MessageKey.S1_IS_NOT_A_CLAN_LEADER)
                            .text(name)
                            .build());
                    showMainPage(activeChar);
                    return false;
                }

                if (st.hasMoreTokens()) {
                    parameter = st.nextToken(); // clanname|nothing|nothing|level|alliancename|rep_points
                }

                ValueDeed.changes(player);
                switch (action) {
                    case "create": {
                        if ((parameter == null) || parameter.isEmpty()) {
                            activeChar.sendSysMessage("Please, enter clan name.");
                            showMainPage(activeChar);
                            return false;
                        }

                        final long cet = player.getClanCreateExpiryTime();
                        player.setClanCreateExpiryTime(0);
                        final String clanName = parameter;
                        final Player leader = player;
                        final Consumer<String> audit = ValueDeed.answerLater();
                        ClanFounding.getInstance().found(leader, clanName, created -> {
                            audit.accept(
                                    created
                                            ? "clan " + clanName + " is founded"
                                            : "nothing changed, no clan is founded");
                            if (created) {
                                activeChar.sendSysMessage("Clan " + clanName + " created. Leader: " + leader.getName());
                                return;
                            }

                            leader.setClanCreateExpiryTime(cet);
                            activeChar.sendSysMessage("There was a problem while creating the clan.");
                            showMainPage(activeChar);
                        });
                        return true;
                    }
                    case "dismiss": {
                        final Clan clan = player.getClan();
                        final ItemContainer warehouse = clan.getWarehouse();
                        ValueDeed.add(
                                "clan %s [%d] is dissolved, it holds castle %d, fort %d, hall %d, %d adena and %d other stacks in its warehouse, alliance %s"
                                        .formatted(
                                                clan.getName(),
                                                clan.getId(),
                                                clan.getCastleId(),
                                                clan.getFortId(),
                                                clan.getHideoutId(),
                                                warehouse.getAdena(),
                                                warehouse.getItems().stream()
                                                        .filter(item -> item.getId() != Inventory.ADENA_ID)
                                                        .count(),
                                                clan.getAllyId() > 0 ? clan.getAllyName() : "none"));
                        ClanDissolution.getInstance().dissolve(clan);
                        activeChar.sendSysMessage("The clan is being disbanded.");
                        return true;
                    }
                    case "info": {
                        final Clan clan;
                        if (parameter != null) {
                            clan = ClanTable.getInstance().getClanByName(parameter);
                        } else {
                            clan = player.getClan();
                        }

                        if (clan == null) {
                            activeChar.tell(MessageKey.THAT_CLAN_DOES_NOT_EXIST);
                            return false;
                        }

                        activeChar.tell(new ClanInspected(player.getName(), ClanWindows.windowOf(clan)));
                        return true;
                    }
                    case "setlevel": {
                        if (parameter == null) {
                            activeChar.sendSysMessage("Usage: //pledge <setlevel|rep> <number>");
                            showMainPage(activeChar);
                            return false;
                        }

                        final Clan clan = player.getClan();
                        int level = clan.getLevel();
                        try {
                            level = Integer.parseInt(parameter);
                        } catch (NumberFormatException nfe) {
                            activeChar.sendSysMessage("Level incorrect.");
                            activeChar.sendSysMessage("Usage: //pledge <setlevel|rep> <number>");
                            showMainPage(activeChar);
                            return false;
                        }

                        if ((level >= 0) && (level <= MAX_CLAN_LEVEL)) {
                            ClanGrowth.changeLevel(clan, level);
                            activeChar.sendSysMessage("You set level " + level + " for clan " + clan.getName());
                            return true;
                        }

                        activeChar.sendSysMessage("Level incorrect.");
                        activeChar.sendSysMessage("Usage: //pledge <setlevel|rep> <number>");
                        showMainPage(activeChar);
                        return false;
                    }
                    case "ally": {
                        if (parameter == null) {
                            activeChar.tell(MessageKey.INCORRECT_ALLIANCE_NAME_PLEASE_TRY_AGAIN);
                            return false;
                        }

                        Alliances.create(player, parameter, activeChar);
                        return true;
                    }
                    case "rep": {
                        if (parameter == null) {
                            activeChar.sendSysMessage("Usage: //pledge <setlevel|rep> <number>");
                            showMainPage(activeChar);
                            return false;
                        }

                        final Clan clan = player.getClan();
                        int points = clan.getReputationScore();
                        try {
                            points = Integer.parseInt(parameter);
                        } catch (NumberFormatException nfe) {
                            activeChar.sendSysMessage("Points incorrect.");
                            activeChar.sendSysMessage("Usage: //pledge <setlevel|rep> <number>");
                            showMainPage(activeChar);
                            return false;
                        }

                        if (clan.getLevel() < REP_POINTS_REWARD_LEVEL) {
                            activeChar.sendSysMessage("Only clans of level 5 or above may receive reputation points.");
                            showMainPage(activeChar);
                            return false;
                        }

                        try {
                            clan.addReputationScore(points);
                            activeChar.sendSysMessage("You " + (points > 0 ? "add " : "remove ") + Math.abs(points)
                                    + " points " + (points > 0 ? "to " : "from ") + clan.getName()
                                    + "'s reputation. Their current score is " + clan.getReputationScore());
                            showMainPage(activeChar);
                            return false;
                        } catch (Exception e) {
                            activeChar.sendSysMessage("Usage: //pledge <rep> <number>");
                        }
                        break;
                    }
                    default: {
                        activeChar.sendSysMessage("Clan action not allowed.");
                        showMainPage(activeChar);
                        return false;
                    }
                }
            }
            default: {
                activeChar.sendSysMessage("Clan command not allowed.");
                showMainPage(activeChar);
            }
        }

        return false;
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    @Override
    public Set<String> valueCommands() {
        return Set.of(ADMIN_COMMANDS);
    }

    private void showMainPage(Player activeChar) {
        AdminHtml.showAdminHtml(activeChar, "game_menu.htm");
    }
}
