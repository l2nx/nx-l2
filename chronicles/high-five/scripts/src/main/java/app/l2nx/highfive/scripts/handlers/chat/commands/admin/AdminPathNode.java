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

import app.l2nx.engine.geo.GeoPath;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.handler.IAdminCommandHandler;

public class AdminPathNode implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {"admin_path_find"};

    @Override
    public boolean onCommand(String command, Player activeChar) {
        if (command.equals("admin_path_find")) {
            if (!Geo.pathfinding()) {
                activeChar.sendSysMessage("PathFinding is disabled.");
                return true;
            }

            if (activeChar.getTarget() != null) {
                final GeoPath path = Geo.findPath(activeChar, activeChar.getTarget(), true);
                if (!path.complete()) {
                    activeChar.sendSysMessage("No Route! Nearest reachable place:");
                }

                for (GeoPoint a : path.turns()) {
                    activeChar.sendSysMessage("x:" + a.x() + " y:" + a.y() + " z:" + a.z());
                }
            } else {
                activeChar.sendSysMessage("No Target!");
            }
        }

        return true;
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
