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
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.vitality.Vitality;
import java.util.Set;
import java.util.StringTokenizer;

/**
 * @author Psychokiller1888
 */
public class AdminVitality implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {
        "admin_set_vitality",
        "admin_set_vitality_level",
        "admin_full_vitality",
        "admin_empty_vitality",
        "admin_get_vitality"
    };

    @Override
    public boolean onCommand(String command, Player activeChar) {
        if (activeChar == null) {
            return false;
        }

        if (!GameSettings.VITALITY.get().enabled()) {
            activeChar.sendSysMessage("Vitality is not enabled on the server!");
            return false;
        }

        int level = 0;
        int vitality = 0;

        final StringTokenizer st = new StringTokenizer(command, " ");
        final String cmd = st.nextToken();
        if ((activeChar.getTarget() != null) && activeChar.getTarget().isPlayer()) {
            Player target;
            target = activeChar.getTarget().asPlayer();
            if (cmd.equals("admin_set_vitality")) {
                try {
                    vitality = Integer.parseInt(st.nextToken());
                } catch (Exception e) {
                    activeChar.sendSysMessage("Incorrect vitality");
                }

                ValueDeed.changes(target);
                Vitality.set(target, vitality);
                target.sendMessage("Admin set your Vitality points to " + vitality);
            } else if (cmd.equals("admin_set_vitality_level")) {
                try {
                    level = Integer.parseInt(st.nextToken());
                } catch (Exception e) {
                    activeChar.sendSysMessage("Incorrect vitality level (0-4)");
                }

                if ((level >= 0) && (level <= 4)) {
                    if (level == 0) {
                        vitality = Vitality.MIN_POINTS;
                    } else {
                        vitality = Vitality.limitOf(level - 1);
                    }

                    ValueDeed.changes(target);
                    Vitality.set(target, vitality);
                    target.sendMessage("Admin set your Vitality level to " + level);
                } else {
                    activeChar.sendSysMessage("Incorrect vitality level (0-4)");
                }
            } else if (cmd.equals("admin_full_vitality")) {
                ValueDeed.changes(target);
                Vitality.set(target, Vitality.MAX_POINTS);
                target.sendMessage("Admin completly recharged your Vitality");
            } else if (cmd.equals("admin_empty_vitality")) {
                ValueDeed.changes(target);
                Vitality.set(target, Vitality.MIN_POINTS);
                target.sendMessage("Admin completly emptied your Vitality");
            } else if (cmd.equals("admin_get_vitality")) {
                level = Vitality.levelOf(target);
                vitality = Vitality.pointsOf(target);
                activeChar.sendSysMessage("Player vitality level: " + level);
                activeChar.sendSysMessage("Player vitality points: " + vitality);
            }

            return true;
        }

        activeChar.sendSysMessage("Target not found or not a player");
        return false;
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    @Override
    public Set<String> valueCommands() {
        return Set.of("admin_set_vitality", "admin_set_vitality_level", "admin_full_vitality", "admin_empty_vitality");
    }

    public static void main(String[] args) {
        new AdminVitality();
    }
}
