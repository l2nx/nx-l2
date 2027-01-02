/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.door;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.templates.DoorTemplate;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

/** Opens and closes doors: alone, with their group, with the door that hangs on them, and by the clock. */
@Slf4j
public final class Doors {
    private static final ComponentKey<Closing> CLOSING = ComponentKey.of(Closing.class);

    private Doors() {}

    /** The door closes itself when the time comes. */
    private record Closing(ScheduledFuture<?> task) {}

    /** In the open world. */
    public static Door get(int doorId) {
        final Door door = DoorData.getInstance().getDoor(doorId);
        if (door == null) {
            throw new IllegalArgumentException("No door " + doorId);
        }
        return door;
    }

    /** One that closes by itself has its whole time again, also when it was open already. */
    public static void open(Door door) {
        WorldPartition.assertOwner();
        if (door.getGroupName() != null) {
            moveGroup(door, true);
        } else {
            if (!door.isOpen()) {
                move(door, true);
            }
            closeLater(door);
        }
    }

    public static void close(Door door) {
        WorldPartition.assertOwner();
        stayAsItIs(door);
        if (door.getGroupName() != null) {
            moveGroup(door, false);
        } else if (door.isOpen()) {
            move(door, false);
        }
    }

    /** From its creation on a door with a clock opens and closes by it. */
    public static void startClock(Door door) {
        if (door.isOpenableByTime()) {
            final DoorTemplate template = door.getTemplate();
            moveLater(door, door.isOpen() ? template.getOpenTime() : template.getCloseTime());
        }
    }

    private static void moveLater(Door door, int seconds) {
        final DoorTemplate template = door.getTemplate();
        final int extra = template.getRandomTime() > 0 ? ClockBridge.random().nextInt(template.getRandomTime()) : 0;
        WorldPartition.loop()
                .schedule(
                        () -> {
                            if (door.isOpen()) {
                                close(door);
                            } else {
                                open(door);
                            }
                            moveLater(door, door.isOpen() ? template.getCloseTime() : template.getOpenTime());
                        },
                        seconds + extra,
                        TimeUnit.SECONDS);
    }

    private static void move(Door door, boolean open) {
        door.setOpen(open);
        if (door.getChildId() > 0) {
            final Door child = sibling(door, door.getChildId());
            if (child == null) {
                log.warn("Cannot find child id: {}", door.getChildId());
            } else {
                follow(child, open);
            }
        }
        door.broadcastStatusUpdate();
    }

    private static void follow(Door child, boolean masterOpen) {
        final DoorTemplate template = child.getTemplate();
        switch (masterOpen ? template.getMasterDoorOpen() : template.getMasterDoorClose()) {
            case 1 -> open(child);
            case -1 -> close(child);
            default -> {}
        }
    }

    private static void moveGroup(Door door, boolean open) {
        Door first = null;
        for (Integer id : DoorData.getInstance().getDoorsByGroup(door.getGroupName())) {
            final Door member = sibling(door, id);
            if (first == null) {
                first = member;
            }
            if (member.isOpen() != open) {
                move(member, open);
            }
        }
        if ((first != null) && open) {
            // It closes the others with it.
            closeLater(first);
        }
    }

    // Instance doors are not in DoorData.
    private static Door sibling(Door door, int doorId) {
        if (!door.isInInstance()) {
            return DoorData.getInstance().getDoor(doorId);
        }
        final Instance instance = InstanceManager.getInstance().getInstance(door.getInstanceId());
        return instance == null ? null : instance.getDoor(doorId);
    }

    private static void closeLater(Door door) {
        final DoorTemplate template = door.getTemplate();
        if ((template.getCloseTime() < 0) || door.isOpenableByTime() || (template.getClanHallId() > 0)) {
            return;
        }
        stayAsItIs(door);
        CLOSING.attach(
                door,
                new Closing(
                        WorldPartition.loop().schedule(() -> close(door), template.getCloseTime(), TimeUnit.SECONDS)));
    }

    private static void stayAsItIs(Door door) {
        final Closing closing = CLOSING.get(door);
        if (closing != null) {
            CLOSING.detach(door);
            closing.task().cancel(false);
        }
    }
}
