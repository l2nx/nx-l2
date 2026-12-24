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

import app.l2nx.highfive.data.xml.TransformData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.transform.Transformations;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.shape.Shapes;

public class AdminRide implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {
        "admin_ride_horse",
        "admin_ride_bike",
        "admin_ride_wyvern",
        "admin_ride_strider",
        "admin_unride_wyvern",
        "admin_unride_strider",
        "admin_unride",
        "admin_ride_wolf",
        "admin_unride_wolf",
    };

    private static final int PURPLE_MANED_HORSE_TRANSFORMATION_ID = 106;

    private static final int JET_BIKE_TRANSFORMATION_ID = 20001;

    @Override
    public boolean onCommand(String command, Player activeChar) {
        final Player player = getRideTarget(activeChar);
        if (player == null) {
            return false;
        }

        if (command.startsWith("admin_ride")) {
            if (player.isMounted() || player.hasSummon()) {
                activeChar.sendSysMessage("Target already have a summon.");
                return false;
            }

            int petRideId;
            if (command.startsWith("admin_ride_wyvern")) {
                petRideId = 12621;
            } else if (command.startsWith("admin_ride_strider")) {
                petRideId = 12526;
            } else if (command.startsWith("admin_ride_wolf")) {
                petRideId = 16041;
            } else if (command.startsWith("admin_ride_horse")) // handled using transformation
            {
                if (Shapes.isTransformed(player) || Shapes.isInStance(player)) {
                    activeChar.tell(MessageKey.YOU_ALREADY_POLYMORPHED_AND_CANNOT_POLYMORPH_AGAIN);
                } else {
                    TransformData.getInstance().transformPlayer(PURPLE_MANED_HORSE_TRANSFORMATION_ID, player);
                }

                return true;
            } else if (command.startsWith("admin_ride_bike")) // handled using transformation
            {
                if (Shapes.isTransformed(player) || Shapes.isInStance(player)) {
                    activeChar.tell(MessageKey.YOU_ALREADY_POLYMORPHED_AND_CANNOT_POLYMORPH_AGAIN);
                } else {
                    TransformData.getInstance().transformPlayer(JET_BIKE_TRANSFORMATION_ID, player);
                }

                return true;
            } else {
                activeChar.sendSysMessage("Command '" + command + "' not recognized");
                return false;
            }

            Mounts.mount(player, petRideId, false);
            return false;
        } else if (command.startsWith("admin_unride")) {
            if (Shapes.idOf(player) == PURPLE_MANED_HORSE_TRANSFORMATION_ID) {
                Transformations.end(player);
            }

            if (Shapes.idOf(player) == JET_BIKE_TRANSFORMATION_ID) {
                Transformations.end(player);
            } else {
                Mounts.dismount(player);
            }
        }

        return true;
    }

    private Player getRideTarget(Player activeChar) {
        Player player = null;
        if ((activeChar.getTarget() == null)
                || (activeChar.getTarget().getObjectId() == activeChar.getObjectId())
                || !activeChar.getTarget().isPlayer()) {
            player = activeChar;
        } else {
            player = activeChar.getTarget().asPlayer();
        }

        return player;
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
