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

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.managers.InstanceManager;
import java.util.StringTokenizer;
import org.apache.commons.lang3.StringUtils;

/**
 * @author evill33t, GodKratos
 */
public class AdminInstance implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {
        "admin_setinstance", "admin_createinstance", "admin_destroyinstance", "admin_listinstances"
    };

    @Override
    public boolean onCommand(String command, Player activeChar) {
        final StringTokenizer st = new StringTokenizer(command);
        st.nextToken();

        // create new instance
        if (command.startsWith("admin_createinstance")) {
            final String[] parts = command.split(" ");
            if ((parts.length != 3) || !StringUtils.isNumeric(parts[2])) {
                activeChar.sendSysMessage(
                        "Example: //createinstance <id> <templateId> - ids => 300000 are reserved for dynamic instances");
            } else {
                try {
                    final int id = Integer.parseInt(parts[1]);
                    if ((id < 300000)
                            && InstanceManager.getInstance()
                                    .createInstanceFromTemplate(id, Integer.parseInt(parts[2]))) {
                        activeChar.sendSysMessage("Instance created.");
                    } else {
                        activeChar.sendSysMessage("Failed to create instance.");
                    }

                    return true;
                } catch (Exception e) {
                    activeChar.sendSysMessage("Failed loading: " + parts[1] + " " + parts[2]);
                    return false;
                }
            }
        } else if (command.startsWith("admin_listinstances")) {
            int counter = 0;
            for (Instance instance :
                    InstanceManager.getInstance().getInstances().values()) {
                final InstanceWorld world = InstanceManager.getInstance().getWorld(instance.getId());
                if (world != null) {
                    counter++;
                    activeChar.sendSysMessage("Id: " + instance.getId() + " Name: "
                            + InstanceManager.getInstance().getInstanceIdName(world.getTemplateId()));
                }
            }

            if (counter == 0) {
                activeChar.sendSysMessage("No active instances.");
            }
        } else if (command.startsWith("admin_setinstance")) {
            try {
                final int val = Integer.parseInt(st.nextToken());
                if ((val != 0) && (InstanceManager.getInstance().getInstance(val) == null)) {
                    activeChar.sendSysMessage("Instance " + val + " does not exist.");
                    return false;
                }

                final WorldObject target = activeChar.getTarget();
                if ((target == null) || target.isSummon()) // Don't separate summons from masters
                {
                    activeChar.sendSysMessage("Incorrect target.");
                    return false;
                }

                target.setInstanceId(val);
                if (target.isPlayer()) {
                    final Player player = target.asPlayer();
                    player.sendMessage("Admin set your instance to:" + val);
                    player.teleToLocation(player.getLocation());
                } else {
                    World.updateVisibility(target);
                }

                activeChar.sendSysMessage("Moved " + target.getName() + " to instance " + target.getInstanceId() + ".");
                return true;
            } catch (Exception e) {
                activeChar.sendSysMessage("Use //setinstance id");
            }
        } else if (command.startsWith("admin_destroyinstance")) {
            try {
                final int val = Integer.parseInt(st.nextToken());
                InstanceManager.getInstance().destroyInstance(val);
                activeChar.sendSysMessage("Instance destroyed");
            } catch (Exception e) {
                activeChar.sendSysMessage("Use //destroyinstance id");
            }
        }

        return true;
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
