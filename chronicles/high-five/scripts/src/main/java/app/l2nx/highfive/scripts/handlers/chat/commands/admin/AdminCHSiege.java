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

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import lombok.extern.slf4j.Slf4j;

/**
 * @author BiggBoss
 */
@Slf4j
public class AdminCHSiege implements IAdminCommandHandler {
    /** Strict: by default the 30th of February is the last day of it, and 24:00 the next midnight. */
    private static final DateTimeFormatter SIEGE_DATE =
            DateTimeFormatter.ofPattern("d-M-uuuu;H:m").withResolverStyle(ResolverStyle.STRICT);

    private static final String[] COMMANDS = {
        "admin_chsiege_siegablehall",
        "admin_chsiege_startSiege",
        "admin_chsiege_endsSiege",
        "admin_chsiege_setSiegeDate",
        "admin_chsiege_addAttacker",
        "admin_chsiege_removeAttacker",
        "admin_chsiege_clearAttackers",
        "admin_chsiege_listAttackers",
        "admin_chsiege_forwardSiege"
    };

    @Override
    public String[] getCommandList() {
        return COMMANDS;
    }

    @Override
    public boolean onCommand(String command, Player activeChar) {
        final String[] split = command.split(" ");
        SiegableHall hall = null;
        if (GameSettings.DEVELOPMENT.get().withoutQuests()) {
            activeChar.sendSysMessage("l2nx.development.without-quests is on; Clan Hall Sieges are disabled!");
            return false;
        }

        if (split.length < 2) {
            activeChar.sendSysMessage("You have to specify the hall id at least");
            return false;
        }

        hall = getHall(split[1], activeChar);
        if (hall == null) {
            activeChar.sendSysMessage("Could not find he desired siegable hall (" + split[1] + ")");
            return false;
        }

        if (hall.getSiege() == null) {
            activeChar.sendSysMessage("The given hall does not have any attached siege!");
            return false;
        }

        if (split[0].equals(COMMANDS[1])) {
            if (hall.isInSiege()) {
                activeChar.sendSysMessage("The requested clan hall is alredy in siege!");
            } else {
                hall.getSiege().enlistOwner();
                hall.getSiege().startSiege();
            }
        } else if (split[0].equals(COMMANDS[2])) {
            if (!hall.isInSiege()) {
                activeChar.sendSysMessage("The requested clan hall is not in siege!");
            } else {
                hall.getSiege().endSiege();
            }
        } else if (split[0].equals(COMMANDS[3])) {
            if (!hall.isRegistering()) {
                activeChar.sendSysMessage("Cannot change siege date while hall is in siege");
            } else {
                setSiegeDate(activeChar, hall, split.length < 3 ? null : split[2]);
            }
        } else if (split[0].equals(COMMANDS[4])) {
            if (hall.isInSiege()) {
                activeChar.sendSysMessage("The clan hall is in siege, cannot add attackers now.");
                return false;
            }

            Clan attacker = null;
            if (split.length < 3) {
                final WorldObject rawTarget = activeChar.getTarget();
                Player target = null;
                if (rawTarget == null) {
                    activeChar.sendSysMessage("You must target a clan member of the attacker!");
                } else if (!rawTarget.isPlayer()) {
                    activeChar.sendSysMessage("You must target a player with clan!");
                } else if ((target = rawTarget.asPlayer()).getClan() == null) {
                    activeChar.sendSysMessage("Your target does not have any clan!");
                } else if (hall.getSiege().checkIsAttacker(target.getClan())) {
                    activeChar.sendSysMessage("Your target's clan is alredy participating!");
                } else {
                    attacker = target.getClan();
                }
            } else {
                final Clan rawClan = ClanTable.getInstance().getClanByName(split[2]);
                if (rawClan == null) {
                    activeChar.sendSysMessage("The given clan does not exist!");
                } else if (hall.getSiege().checkIsAttacker(rawClan)) {
                    activeChar.sendSysMessage("The given clan is alredy participating!");
                } else {
                    attacker = rawClan;
                }
            }

            if (attacker != null) {
                hall.addAttacker(attacker);
            }
        } else if (split[0].equals(COMMANDS[5])) {
            if (hall.isInSiege()) {
                activeChar.sendSysMessage("The clan hall is in siege, cannot remove attackers now.");
                return false;
            }

            if (split.length < 3) {
                final WorldObject rawTarget = activeChar.getTarget();
                Player target = null;
                if (rawTarget == null) {
                    activeChar.sendSysMessage("You must target a clan member of the attacker!");
                } else if (!rawTarget.isPlayer()) {
                    activeChar.sendSysMessage("You must target a player with clan!");
                } else if ((target = rawTarget.asPlayer()).getClan() == null) {
                    activeChar.sendSysMessage("Your target does not have any clan!");
                } else if (!hall.getSiege().checkIsAttacker(target.getClan())) {
                    activeChar.sendSysMessage("Your target's clan is not participating!");
                } else {
                    hall.removeAttacker(target.getClan());
                }
            } else {
                final Clan rawClan = ClanTable.getInstance().getClanByName(split[2]);
                if (rawClan == null) {
                    activeChar.sendSysMessage("The given clan does not exist!");
                } else if (!hall.getSiege().checkIsAttacker(rawClan)) {
                    activeChar.sendSysMessage("The given clan is not participating!");
                } else {
                    hall.removeAttacker(rawClan);
                }
            }
        } else if (split[0].equals(COMMANDS[6])) {
            if (hall.isInSiege()) {
                activeChar.sendSysMessage("The requested hall is in siege right now, cannot clear attacker list!");
            } else {
                hall.getSiege().clearAttackers();
            }
        } else if (split[0].equals(COMMANDS[7])) {
            hall.showSiegeInfo(activeChar);
        } else if (split[0].equals(COMMANDS[8])) {
            final ClanHallSiege<?> siegable = hall.getSiege();
            siegable.cancelSiegeTask();
            switch (hall.getSiegeStatus()) {
                case REGISTERING: {
                    siegable.prepareOwner();
                    break;
                }
                case WAITING_BATTLE: {
                    siegable.startSiege();
                    break;
                }
                case RUNNING: {
                    siegable.endSiege();
                    break;
                }
            }
        }

        sendSiegableHallPage(activeChar, split[1], hall);
        return false;
    }

    private static void setSiegeDate(Player gm, SiegableHall hall, String text) {
        final Instant date = dateOf(text);
        if (date == null) {
            gm.sendSysMessage("There is no such date. The format is DD-MM-YYYY;HH:MM");
        } else if (!date.isAfter(ClockBridge.wallClock().instant())) {
            gm.sendSysMessage("The given time is in the past!");
        } else {
            hall.setNextSiegeDate(date.toEpochMilli());
            hall.getSiege().updateSiege();
            gm.sendMessage(hall.getName() + " siege: " + hall.getSiegeDate().getTime());
        }
    }

    /** @return {@code null} for what is no date */
    static Instant dateOf(String text) {
        try {
            return text == null
                    ? null
                    : LocalDateTime.parse(text, SIEGE_DATE)
                            .atZone(ClockBridge.wallClock().getZone())
                            .toInstant();
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private SiegableHall getHall(String id, Player gm) {
        final int ch = parseInt(id);
        if (ch == 0) {
            gm.sendMessage("Wrong clan hall id, unparseable id!");
            return null;
        }

        final SiegableHall hall = CHSiegeManager.getInstance().getSiegableHall(ch);
        if (hall == null) {
            gm.sendMessage("Could not find the clan hall.");
        }

        return hall;
    }

    private int parseInt(String st) {
        int val = 0;
        try {
            val = Integer.parseInt(st);
        } catch (NumberFormatException e) {
            log.warn("Problem with AdminCHSiege: {}", e.getMessage());
        }

        return val;
    }

    private void sendSiegableHallPage(Player activeChar, String hallId, SiegableHall hall) {
        final HtmlDialog msg = new HtmlDialog();
        msg.setFile(null, "data/html/admin/siegablehall.htm");
        msg.replace("%clanhallId%", hallId);
        msg.replace("%clanhallName%", hall.getName());
        if (hall.getOwnerId() > 0) {
            final Clan owner = ClanTable.getInstance().getClan(hall.getOwnerId());
            if (owner != null) {
                msg.replace("%clanhallOwner%", owner.getName());
            } else {
                msg.replace("%clanhallOwner%", "No Owner");
            }
        } else {
            msg.replace("%clanhallOwner%", "No Owner");
        }

        activeChar.showHtml(msg);
    }
}
