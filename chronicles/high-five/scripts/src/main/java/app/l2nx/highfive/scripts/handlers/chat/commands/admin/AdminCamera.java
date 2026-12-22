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
                            "Usage: //cam distance yaw pitch travel stay ignored turn rise wide relAngle");
                    return false;
                }

                final int[] numbers = numbersOf(com);
                show(
                        activeChar,
                        CameraMoved.of(target, numbers[0], numbers[1], numbers[2], numbers[3], numbers[4]),
                        Arrays.copyOfRange(numbers, 6, numbers.length));
                break;
            }
            case "admin_camex": {
                if (com.length != 10) {
                    activeChar.sendSysMessage("Usage: //camex distance yaw pitch travel stay turn rise wide relAngle");
                    return false;
                }

                final int[] numbers = numbersOf(com);
                show(
                        activeChar,
                        CameraMoved.of(target, numbers[0], numbers[1], numbers[2], numbers[3], numbers[4]),
                        Arrays.copyOfRange(numbers, 5, numbers.length));
                break;
            }
            case "admin_cam3": {
                if (com.length != 12) {
                    activeChar.sendSysMessage(
                            "Usage: //cam3 distance yaw pitch travel ignored stay turn rise wide relAngle unknown");
                    return false;
                }

                final int[] numbers = numbersOf(com);
                show(
                        activeChar,
                        CameraMoved.of(target, numbers[0], numbers[1], numbers[2], numbers[3], numbers[5]),
                        Arrays.copyOfRange(numbers, 6, numbers.length));
                break;
            }
        }

        return true;
    }

    /** @param rest the turn, the rise, the wide picture (0 or 1), the relative angle and, if given, the unknown number */
    private static void show(Player viewer, CameraMoved shot, int... rest) {
        final CameraMoved whole = shot.turning(rest[0], rest[1]).angled(rest[3], rest.length > 4 ? rest[4] : 0);
        viewer.tell(rest[2] == 0 ? whole : whole.inWidescreen());
    }

    private static int[] numbersOf(String... words) {
        return Arrays.stream(words).skip(1).mapToInt(Integer::parseInt).toArray();
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
