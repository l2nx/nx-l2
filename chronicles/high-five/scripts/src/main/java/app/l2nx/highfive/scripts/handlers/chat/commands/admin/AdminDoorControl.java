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

import app.l2nx.highfive.admin.Drawing;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.MassWork.Kind;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;

/**
 * This class handles following admin commands: - open1 = open coloseum door 24190001 - open2 = open coloseum door 24190002 - open3 = open coloseum door 24190003 - open4 = open coloseum door 24190004 - openall = open all coloseum door - close1 = close coloseum door 24190001 - close2 = close coloseum
 * door 24190002 - close3 = close coloseum door 24190003 - close4 = close coloseum door 24190004 - closeall = close all coloseum door - open = open selected door - close = close selected door
 * @version $Revision: 1.2.4.5 $ $Date: 2005/04/11 10:06:06 $
 */
@Slf4j
public class AdminDoorControl implements IAdminCommandHandler {

    private static final ComponentKey<ShownDoors> SHOWN_DOORS = ComponentKey.of(ShownDoors.class);

    private static final String[] ADMIN_COMMANDS = {
        "admin_open", "admin_close", "admin_openall", "admin_closeall", "admin_showdoors",
    };

    @Override
    public boolean onCommand(String command, Player activeChar) {
        try {
            if (command.startsWith("admin_open ")) {
                final int doorId = Integer.parseInt(command.substring(11));
                final Door door = DoorData.getInstance().getDoor(doorId);
                if (door != null) {
                    Doors.open(door);
                } else {
                    for (Castle castle : CastleManager.getInstance().getCastles()) {
                        if (castle.getDoor(doorId) != null) {
                            Doors.open(castle.getDoor(doorId));
                        }
                    }
                }
            } else if (command.startsWith("admin_close ")) {
                final int doorId = Integer.parseInt(command.substring(12));
                final Door door = DoorData.getInstance().getDoor(doorId);
                if (door != null) {
                    Doors.close(door);
                } else {
                    for (Castle castle : CastleManager.getInstance().getCastles()) {
                        if (castle.getDoor(doorId) != null) {
                            Doors.close(castle.getDoor(doorId));
                        }
                    }
                }
            } else if (command.equals("admin_closeall")) {
                Crowd.each(Kind.CROWD, everyDoor(), Doors::close, () -> {});
            } else if (command.equals("admin_openall")) {
                Crowd.each(Kind.CROWD, everyDoor(), Doors::open, () -> {});
            } else if (command.equals("admin_open")) {
                final WorldObject target = activeChar.getTarget();
                if ((target != null) && target.isDoor()) {
                    Doors.open(target.asDoor());
                } else {
                    activeChar.sendSysMessage("Incorrect target.");
                }
            } else if (command.equals("admin_close")) {
                final WorldObject target = activeChar.getTarget();
                if ((target != null) && target.isDoor()) {
                    Doors.close(target.asDoor());
                } else {
                    activeChar.sendSysMessage("Incorrect target.");
                }
            } else if (command.contains("admin_showdoors")) {
                if (command.contains("off")) {
                    final ShownDoors shown = SHOWN_DOORS.get(activeChar);
                    if (shown == null) {
                        return true;
                    }

                    for (int doorId : shown.ids()) {
                        final Drawing exsp = new Drawing("Door" + doorId, activeChar.getX(), activeChar.getY(), -16000);
                        exsp.addLine(
                                Color.BLACK,
                                activeChar.getX(),
                                activeChar.getY(),
                                -16000,
                                activeChar.getX(),
                                activeChar.getY(),
                                -16000);
                        activeChar.tell(exsp.shown());
                    }

                    SHOWN_DOORS.detach(activeChar);
                } else {
                    if (SHOWN_DOORS.get(activeChar) == null) {
                        SHOWN_DOORS.attach(activeChar, new ShownDoors(new HashSet<>()));
                    }
                    final Set<Integer> doorIds = SHOWN_DOORS.require(activeChar).ids();

                    World.forEachVisibleObject(activeChar, Door.class, door -> {
                        if (doorIds.contains(door.getId())) {
                            return;
                        }

                        doorIds.add(door.getId());

                        final Drawing packet =
                                new Drawing("Door" + door.getId(), activeChar.getX(), activeChar.getY(), -16000);
                        final Color color = door.isOpen() ? Color.GREEN : Color.RED;

                        // box 1
                        packet.addLine(
                                color,
                                door.getX(0),
                                door.getY(0),
                                door.getZMin(),
                                door.getX(1),
                                door.getY(1),
                                door.getZMin());
                        packet.addLine(
                                color,
                                door.getX(1),
                                door.getY(1),
                                door.getZMin(),
                                door.getX(2),
                                door.getY(2),
                                door.getZMax());
                        packet.addLine(
                                color,
                                door.getX(2),
                                door.getY(2),
                                door.getZMax(),
                                door.getX(3),
                                door.getY(3),
                                door.getZMax());
                        packet.addLine(
                                color,
                                door.getX(3),
                                door.getY(3),
                                door.getZMax(),
                                door.getX(0),
                                door.getY(0),
                                door.getZMin());

                        // box 2
                        packet.addLine(
                                color,
                                door.getX(0),
                                door.getY(0),
                                door.getZMax(),
                                door.getX(1),
                                door.getY(1),
                                door.getZMax());
                        packet.addLine(
                                color,
                                door.getX(1),
                                door.getY(1),
                                door.getZMax(),
                                door.getX(2),
                                door.getY(2),
                                door.getZMin());
                        packet.addLine(
                                color,
                                door.getX(2),
                                door.getY(2),
                                door.getZMin(),
                                door.getX(3),
                                door.getY(3),
                                door.getZMin());
                        packet.addLine(
                                color,
                                door.getX(3),
                                door.getY(3),
                                door.getZMin(),
                                door.getX(0),
                                door.getY(0),
                                door.getZMax());

                        // diagonals
                        packet.addLine(
                                color,
                                door.getX(0),
                                door.getY(0),
                                door.getZMin(),
                                door.getX(1),
                                door.getY(1),
                                door.getZMax());
                        packet.addLine(
                                color,
                                door.getX(2),
                                door.getY(2),
                                door.getZMin(),
                                door.getX(3),
                                door.getY(3),
                                door.getZMax());
                        packet.addLine(
                                color,
                                door.getX(0),
                                door.getY(0),
                                door.getZMax(),
                                door.getX(1),
                                door.getY(1),
                                door.getZMin());
                        packet.addLine(
                                color,
                                door.getX(2),
                                door.getY(2),
                                door.getZMax(),
                                door.getX(3),
                                door.getY(3),
                                door.getZMin());
                        activeChar.tell(packet.shown());

                        // send message
                        activeChar.sendSysMessage("Found door " + door.getId());
                    });
                }
            }
        } catch (Exception e) {
            log.warn("Problem with AdminDoorControl: {}", e.getMessage());
        }

        return true;
    }

    /** By door id; goes with the player when it leaves the game, as the drawings do. */
    private record ShownDoors(Set<Integer> ids) {}

    private static List<Door> everyDoor() {
        final List<Door> doors = new ArrayList<>(DoorData.getInstance().getDoors());
        for (Castle castle : CastleManager.getInstance().getCastles()) {
            doors.addAll(castle.getDoors());
        }
        return doors;
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
