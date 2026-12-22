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

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.CameraMoved;
import java.util.Arrays;

/**
 * Camera commands.
 * @author Zoey76
 */
public class AdminCamera implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {"admin_cam", "admin_camex", "admin_cam3"};

    @Override
    public boolean onCommand(String command, Player activeChar) {
        if ((activeChar.getTarget() == null) || !activeChar.getTarget().isCreature()) {
            activeChar.tell(MessageKey.YOUR_TARGET_CANNOT_BE_FOUND);
            return false;
        }

        final Creature target = activeChar.getTarget().asCreature();
        final String[] com = command.split(" ");
        switch (com[0]) {
            case "admin_cam": {
                if (com.length != 11) {
                    activeChar.sendSysMessage(
                            "Usage: //cam force angle1 angle2 time range duration relYaw relPitch isWide relAngle");
                    return false;
                }

                show(activeChar, target, com, 5, 7);
                break;
            }
            case "admin_camex": {
                if (com.length != 10) {
                    activeChar.sendSysMessage(
                            "Usage: //camex force angle1 angle2 time duration relYaw relPitch isWide relAngle");
                    return false;
                }

                show(activeChar, target, com, 5, 6);
                break;
            }
            case "admin_cam3": {
                if (com.length != 12) {
                    activeChar.sendSysMessage(
                            "Usage: //cam3 force angle1 angle2 time range duration relYaw relPitch isWide relAngle unk");
                    return false;
                }

                show(activeChar, target, com, 6, 7);
                break;
            }
        }

        return true;
    }

    /**
     * @param stayAt where the time it stays stands in the command
     * @param turnAt the same for the turn; the rise, the wide picture and what has no known meaning follow it
     */
    private static void show(Player viewer, Creature target, String[] command, int stayAt, int turnAt) {
        final int[] numbers =
                Arrays.stream(command).skip(1).mapToInt(Integer::parseInt).toArray();
        final int turn = turnAt - 1;
        final CameraMoved shot = CameraMoved.of(
                        target, numbers[0], numbers[1], numbers[2], numbers[3], numbers[stayAt - 1])
                .turning(numbers[turn], numbers[turn + 1])
                .angled(numbers[turn + 3], numbers.length > turn + 4 ? numbers[turn + 4] : 0);
        viewer.tell(numbers[turn + 2] == 0 ? shot : shot.inWidescreen());
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
