/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import app.l2nx.highfive.admin.ValueDeed;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.entity.residences.ClanHallAuction;
import app.l2nx.highfive.entity.zone.type.ClanHallZone;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.Calendar;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.StringTokenizer;
import org.apache.commons.lang3.StringUtils;

/**
 * This class handles all siege commands.
 * @author Zoey76
 */
public class AdminSiege implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {
        // Castle commands
        "admin_siege",
        "admin_add_attacker",
        "admin_add_defender",
        "admin_list_siege_clans",
        "admin_clear_siege_list",
        "admin_move_defenders",
        "admin_spawn_doors",
        "admin_endsiege",
        "admin_startsiege",
        "admin_setsiegetime",
        "admin_setcastle",
        "admin_removecastle",

        // Clan hall commands
        "admin_clanhall",
        "admin_clanhallset",
        "admin_clanhalldel",
        "admin_clanhallopendoors",
        "admin_clanhallclosedoors",
        "admin_clanhallteleportself"
    };
    private static final int MAX_MONTHS = 11;

    @Override
    public boolean onCommand(String commandValue, Player activeChar) {
        String command = commandValue;
        final StringTokenizer st = new StringTokenizer(command, " ");
        command = st.nextToken(); // Get actual command

        // Get castle
        Castle castle = null;
        ClanHall clanhall = null;
        if (st.hasMoreTokens()) {
            Player player = null;
            if ((activeChar.getTarget() != null) && activeChar.getTarget().isPlayer()) {
                player = activeChar.getTarget().asPlayer();
            }

            String val = st.nextToken();
            if (command.startsWith("admin_clanhall")) {
                if (StringUtils.isNumeric(val)) {
                    clanhall = ClanHallTable.getInstance().getClanHallById(Integer.parseInt(val));
                    Clan clan = null;
                    switch (command) {
                        case "admin_clanhallset": {
                            if ((player == null) || (player.getClan() == null)) {
                                activeChar.tell(MessageKey.INVALID_TARGET);
                                return false;
                            }

                            if (clanhall.getOwnerId() > 0) {
                                activeChar.sendSysMessage("This Clan Hall is not free!");
                                return false;
                            }

                            ValueDeed.changes(player);
                            clan = player.getClan();
                            // Siegable and auctionable halls share the hideout id, which can be 0 for an owner.
                            if ((clan.getHideoutId() > 0)
                                    || (ClanHallTable.getInstance().getAbstractHallByOwner(clan) != null)) {
                                activeChar.sendSysMessage("You have already a Clan Hall!");
                                return false;
                            }

                            if (!clanhall.isSiegableHall()) {
                                final int hallId = clanhall.getId();
                                final Clan owner = clan;
                                WorldPartition.writeBehind().move(() -> {
                                    final ClanHallAuction sale =
                                            ClanHallAuctionManager.getInstance().getAuction(hallId);
                                    if (sale != null) {
                                        ValueDeed.add("the bids for clan hall " + hallId
                                                + " go back to the warehouses of the clans that made them");
                                        sale.cancelWithFullRefunds();
                                    }

                                    ClanHallTable.getInstance().setOwner(hallId, owner);
                                });
                            } else {
                                clanhall.setOwner(clan);
                                clan.setHideoutId(clanhall.getId());
                            }
                            break;
                        }
                        case "admin_clanhalldel": {
                            ValueDeed.ownerBefore(
                                    "clan hall",
                                    clanhall.getId(),
                                    ClanTable.getInstance().getClan(clanhall.getOwnerId()));
                            if (!clanhall.isSiegableHall()) {
                                if (!ClanHallTable.getInstance().isFree(clanhall.getId())) {
                                    final int hallId = clanhall.getId();
                                    WorldPartition.writeBehind().move(() -> {
                                        ClanHallTable.getInstance().setFree(hallId);
                                        ClanHallAuctionManager.getInstance().initNPC(hallId);
                                    });
                                } else {
                                    activeChar.sendSysMessage("This Clan Hall is already free!");
                                }
                            } else {
                                final int oldOwner = clanhall.getOwnerId();
                                if (oldOwner > 0) {
                                    clanhall.free();
                                    clan = ClanTable.getInstance().getClan(oldOwner);
                                    if (clan != null) {
                                        clan.broadcastClanStatus();
                                    }
                                }
                            }
                            break;
                        }
                        case "admin_clanhallopendoors": {
                            clanhall.openCloseDoors(true);
                            break;
                        }
                        case "admin_clanhallclosedoors": {
                            clanhall.openCloseDoors(false);
                            break;
                        }
                        case "admin_clanhallteleportself": {
                            final ClanHallZone zone = clanhall.getZone();
                            if (zone != null) {
                                activeChar.teleToLocation(zone.getSpawnLoc(), true);
                            }
                            break;
                        }
                        default: {
                            if (!clanhall.isSiegableHall()) {
                                showClanHallPage(activeChar, clanhall);
                            } else {
                                showSiegableHallPage(activeChar, (SiegableHall) clanhall);
                            }
                            break;
                        }
                    }
                }
            } else {
                castle = CastleManager.getInstance().getCastle(val);
                switch (command) {
                    case "admin_add_attacker": {
                        if (player == null) {
                            activeChar.tell(MessageKey.INVALID_TARGET);
                        } else {
                            castle.getSiege().registerAttacker(player, true);
                        }
                        break;
                    }
                    case "admin_add_defender": {
                        if (player == null) {
                            activeChar.tell(MessageKey.INVALID_TARGET);
                        } else {
                            castle.getSiege().registerDefender(player, true);
                        }
                        break;
                    }
                    case "admin_clear_siege_list": {
                        castle.getSiege().clearSiegeClan();
                        break;
                    }
                    case "admin_endsiege": {
                        castle.getSiege().endSiege();
                        break;
                    }
                    case "admin_list_siege_clans": {
                        castle.getSiege().listRegisterClan(activeChar);
                        break;
                    }
                    case "admin_move_defenders": {
                        activeChar.sendSysMessage("Not implemented yet.");
                        break;
                    }
                    case "admin_setcastle": {
                        if ((player == null) || (player.getClan() == null)) {
                            activeChar.tell(MessageKey.INVALID_TARGET);
                        } else {
                            final Clan winner = player.getClan();
                            ValueDeed.ownerBefore(
                                    "castle",
                                    castle.getResidenceId(),
                                    ClanTable.getInstance().getClan(castle.getOwnerId()));
                            ValueDeed.changes(player);
                            tellOfTheCirclets(ClanTable.getInstance().getClan(castle.getOwnerId()));
                            if ((winner.getCastleId() > 0) && (winner.getCastleId() != castle.getResidenceId())) {
                                tellOfTheCirclets(winner);
                            }

                            castle.setOwner(winner);
                        }
                        break;
                    }
                    case "admin_removecastle": {
                        final Clan clan = ClanTable.getInstance().getClan(castle.getOwnerId());
                        if (clan != null) {
                            ValueDeed.ownerBefore("castle", castle.getResidenceId(), clan);
                            tellOfTheCirclets(clan);
                            castle.removeOwner(clan);
                        } else {
                            activeChar.sendSysMessage("Unable to remove castle.");
                        }
                        break;
                    }
                    case "admin_setsiegetime": {
                        if (st.hasMoreTokens()) {
                            final long currentTime = ClockBridge.wallMillis();
                            final Calendar calendar = ClockBridge.calendar();
                            calendar.setTimeInMillis(castle.getSiegeDate().getTimeInMillis());
                            val = st.nextToken();
                            final int number;
                            try {
                                number = Integer.parseInt(st.nextToken());
                            } catch (NoSuchElementException | NumberFormatException e) {
                                activeChar.sendSysMessage(
                                        "Usage: //setsiegetime <castle> [month|day|hour|min <number>]");
                                return false;
                            }

                            if ("month".equals(val)) {
                                if ((number < -MAX_MONTHS) || (number > MAX_MONTHS)) {
                                    activeChar.sendSysMessage(
                                            "Unable to change Siege Date - Incorrect month value only -" + MAX_MONTHS
                                                    + " to " + MAX_MONTHS + " is accepted!");
                                    return false;
                                }

                                calendar.add(Calendar.MONTH, number);
                            } else if ("day".equals(val)) {
                                if ((calendar.getActualMinimum(Calendar.DAY_OF_MONTH) > number)
                                        || (calendar.getActualMaximum(Calendar.DAY_OF_MONTH) < number)) {
                                    activeChar.sendSysMessage("Unable to change Siege Date - Incorrect day value only "
                                            + calendar.getActualMinimum(Calendar.DAY_OF_MONTH) + "-"
                                            + calendar.getActualMaximum(Calendar.DAY_OF_MONTH) + " is accepted!");
                                    return false;
                                }

                                calendar.set(Calendar.DAY_OF_MONTH, number);
                            } else if ("hour".equals(val)) {
                                if ((calendar.getActualMinimum(Calendar.HOUR_OF_DAY) > number)
                                        || (calendar.getActualMaximum(Calendar.HOUR_OF_DAY) < number)) {
                                    activeChar.sendSysMessage("Unable to change Siege Date - Incorrect hour value only "
                                            + calendar.getActualMinimum(Calendar.HOUR_OF_DAY) + "-"
                                            + calendar.getActualMaximum(Calendar.HOUR_OF_DAY) + " is accepted!");
                                    return false;
                                }

                                calendar.set(Calendar.HOUR_OF_DAY, number);
                            } else if ("min".equals(val)) {
                                if ((calendar.getActualMinimum(Calendar.MINUTE) > number)
                                        || (calendar.getActualMaximum(Calendar.MINUTE) < number)) {
                                    activeChar.sendSysMessage(
                                            "Unable to change Siege Date - Incorrect minute value only "
                                                    + calendar.getActualMinimum(Calendar.MINUTE) + "-"
                                                    + calendar.getActualMaximum(Calendar.MINUTE) + " is accepted!");
                                    return false;
                                }

                                calendar.set(Calendar.MINUTE, number);
                            }

                            if (calendar.getTimeInMillis() < currentTime) {
                                activeChar.sendSysMessage("Unable to change Siege Date");
                            } else if (calendar.getTimeInMillis()
                                    != castle.getSiegeDate().getTimeInMillis()) {
                                castle.setSiegeDate(calendar.getTimeInMillis());
                                castle.getSiege().saveSiegeDate();
                                activeChar.sendSysMessage(
                                        "Castle siege time for castle " + castle.getName() + " has been changed.");
                            }
                        }

                        showSiegeTimePage(activeChar, castle);
                        break;
                    }
                    case "admin_spawn_doors": {
                        castle.spawnDoor();
                        break;
                    }
                    case "admin_startsiege": {
                        castle.getSiege().startSiege();
                        break;
                    }
                    default: {
                        showSiegePage(activeChar, castle.getName());
                        break;
                    }
                }
            }
        } else {
            showCastleSelectPage(activeChar);
        }

        return true;
    }

    /**
     * Show castle select page.
     * @param player the player
     */
    private void showCastleSelectPage(Player player) {
        int i = 0;
        final HtmlDialog adminReply = new HtmlDialog();
        adminReply.setFile(player, "data/html/admin/castles.htm");
        final StringBuilder cList = new StringBuilder(500);
        for (Castle castle : CastleManager.getInstance().getCastles()) {
            if (castle != null) {
                final String name = castle.getName();
                cList.append("<td fixwidth=90><a action=\"bypass -h admin_siege " + name + "\">" + name + "</a></td>");
                i++;
            }

            if (i > 2) {
                cList.append("</tr><tr>");
                i = 0;
            }
        }

        adminReply.replace("%castles%", cList.toString());
        cList.setLength(0);
        i = 0;
        for (SiegableHall hall :
                CHSiegeManager.getInstance().getConquerableHalls().values()) {
            if (hall != null) {
                cList.append("<td fixwidth=90><a action=\"bypass -h admin_chsiege_siegablehall " + hall.getId() + "\">"
                        + hall.getName() + "</a></td>");
                i++;
            }

            if (i > 1) {
                cList.append("</tr><tr>");
                i = 0;
            }
        }

        adminReply.replace("%siegableHalls%", cList.toString());
        cList.setLength(0);
        i = 0;
        for (ClanHall clanhall : ClanHallTable.getInstance().getClanHalls()) {
            if (clanhall != null) {
                cList.append("<td fixwidth=134><a action=\"bypass -h admin_clanhall " + clanhall.getId() + "\">"
                        + clanhall.getName() + "</a></td>");
                i++;
            }

            if (i > 1) {
                cList.append("</tr><tr>");
                i = 0;
            }
        }

        adminReply.replace("%clanhalls%", cList.toString());
        cList.setLength(0);
        i = 0;
        for (ClanHall clanhall : ClanHallTable.getInstance().getFreeClanHalls()) {
            if (clanhall != null) {
                cList.append("<td fixwidth=134><a action=\"bypass -h admin_clanhall " + clanhall.getId() + "\">"
                        + clanhall.getName() + "</a></td>");
                i++;
            }

            if (i > 1) {
                cList.append("</tr><tr>");
                i = 0;
            }
        }

        adminReply.replace("%freeclanhalls%", cList.toString());
        player.showHtml(adminReply);
    }

    /**
     * Show the siege page.
     * @param player the player
     * @param castleName the castle name
     */
    private void showSiegePage(Player player, String castleName) {
        final HtmlDialog adminReply = new HtmlDialog();
        adminReply.setFile(player, "data/html/admin/castle.htm");
        adminReply.replace("%castleName%", castleName);
        player.showHtml(adminReply);
    }

    /**
     * Show the siege time page.
     * @param player the player
     * @param castle the castle
     */
    private void showSiegeTimePage(Player player, Castle castle) {
        final HtmlDialog adminReply = new HtmlDialog();
        adminReply.setFile(player, "data/html/admin/castlesiegetime.htm");
        adminReply.replace("%castleName%", castle.getName());
        adminReply.replace("%time%", castle.getSiegeDate().getTime().toString());
        final Calendar newDay = ClockBridge.calendar();
        boolean isSunday = false;
        if (newDay.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) {
            isSunday = true;
        } else {
            newDay.set(Calendar.DAY_OF_WEEK, Calendar.SATURDAY);
        }

        if (!SevenSigns.getInstance().isDateInSealValidPeriod(newDay)) {
            newDay.add(Calendar.DAY_OF_MONTH, 7);
        }

        if (isSunday) {
            adminReply.replace("%sundaylink%", String.valueOf(newDay.get(Calendar.DAY_OF_YEAR)));
            adminReply.replace("%sunday%", newDay.get(Calendar.MONTH) + "/" + newDay.get(Calendar.DAY_OF_MONTH));
            newDay.add(Calendar.DAY_OF_MONTH, 13);
            adminReply.replace("%saturdaylink%", String.valueOf(newDay.get(Calendar.DAY_OF_YEAR)));
            adminReply.replace("%saturday%", newDay.get(Calendar.MONTH) + "/" + newDay.get(Calendar.DAY_OF_MONTH));
        } else {
            adminReply.replace("%saturdaylink%", String.valueOf(newDay.get(Calendar.DAY_OF_YEAR)));
            adminReply.replace("%saturday%", newDay.get(Calendar.MONTH) + "/" + newDay.get(Calendar.DAY_OF_MONTH));
            newDay.add(Calendar.DAY_OF_MONTH, 1);
            adminReply.replace("%sundaylink%", String.valueOf(newDay.get(Calendar.DAY_OF_YEAR)));
            adminReply.replace("%sunday%", newDay.get(Calendar.MONTH) + "/" + newDay.get(Calendar.DAY_OF_MONTH));
        }

        player.showHtml(adminReply);
    }

    /**
     * Show the clan hall page.
     * @param player the player
     * @param clanhall the clan hall
     */
    private void showClanHallPage(Player player, ClanHall clanhall) {
        final HtmlDialog adminReply = new HtmlDialog();
        adminReply.setFile(player, "data/html/admin/clanhall.htm");
        adminReply.replace("%clanhallName%", clanhall.getName());
        adminReply.replace("%clanhallId%", String.valueOf(clanhall.getId()));
        final Clan owner = ClanTable.getInstance().getClan(clanhall.getOwnerId());
        adminReply.replace("%clanhallOwner%", (owner == null) ? "None" : owner.getName());
        player.showHtml(adminReply);
    }

    /**
     * Show the siegable hall page.
     * @param player the player
     * @param hall the siegable hall
     */
    private void showSiegableHallPage(Player player, SiegableHall hall) {
        final HtmlDialog msg = new HtmlDialog();
        msg.setFile(null, "data/html/admin/siegablehall.htm");
        msg.replace("%clanhallId%", String.valueOf(hall.getId()));
        msg.replace("%clanhallName%", hall.getName());
        if (hall.getOwnerId() > 0) {
            final Clan owner = ClanTable.getInstance().getClan(hall.getOwnerId());
            msg.replace("%clanhallOwner%", (owner != null) ? owner.getName() : "No Owner");
        } else {
            msg.replace("%clanhallOwner%", "No Owner");
        }

        player.showHtml(msg);
    }

    private static void tellOfTheCirclets(Clan former) {
        if ((former != null) && GameSettings.CLAN.get().takesCircletsBack()) {
            ValueDeed.add("the members of the clan " + former.getName() + " lose the circlets of the castle");
        }
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    @Override
    public Set<String> valueCommands() {
        return Set.of("admin_setcastle", "admin_removecastle", "admin_clanhallset", "admin_clanhalldel");
    }
}
