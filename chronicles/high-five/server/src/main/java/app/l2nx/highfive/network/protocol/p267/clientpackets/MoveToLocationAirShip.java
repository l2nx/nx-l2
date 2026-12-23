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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.VehiclePathPoint;
import app.l2nx.highfive.entity.actor.instance.AirShip;
import app.l2nx.highfive.managers.AirShipManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.util.PacketLimit;

public class MoveToLocationAirShip extends ClientPacket {
    public static final int MIN_Z = -895;
    public static final int MAX_Z = 6105;
    public static final int STEP = 300;

    private int command;
    private int param1;
    private int param2 = 0;

    @Override
    protected void readImpl() {
        command = readInt();
        param1 = readInt();
        if (remaining() > 0) {
            param2 = readInt();
        }
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (!player.isInAirShip()) {
            return;
        }

        final AirShip ship = player.getAirShip();
        if (!ship.isCaptain(player)) {
            return;
        }

        if (!getClient().getFloodProtectors().admits(PacketLimit.DECK)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        int z = ship.getZ();

        switch (command) {
            case 0: {
                if (!ship.canBeControlled()) {
                    return;
                }

                if (param1 < World.GRACIA_MAX_X) {
                    ship.getAI().setIntentionMoveTo(new Location(param1, param2, z));
                }
                break;
            }
            case 1: {
                if (!ship.canBeControlled()) {
                    return;
                }

                ship.getAI().setIntentionActive();
                break;
            }
            case 2: {
                if (!ship.canBeControlled()) {
                    return;
                }

                if (z < World.GRACIA_MAX_Z) {
                    z = Math.min(z + STEP, World.GRACIA_MAX_Z);
                    ship.getAI().setIntentionMoveTo(new Location(ship.getX(), ship.getY(), z));
                }
                break;
            }
            case 3: {
                if (!ship.canBeControlled()) {
                    return;
                }

                if (z > World.GRACIA_MIN_Z) {
                    z = Math.max(z - STEP, World.GRACIA_MIN_Z);
                    ship.getAI().setIntentionMoveTo(new Location(ship.getX(), ship.getY(), z));
                }
                break;
            }
            case 4: {
                if (!ship.isInDock() || ship.isMoving()) {
                    return;
                }

                final VehiclePathPoint[] dst =
                        AirShipManager.getInstance().getTeleportDestination(ship.getDockId(), param1);
                if (dst == null) {
                    return;
                }

                // Consume fuel, if needed.
                final int fuelConsumption = AirShipManager.getInstance().getFuelConsumption(ship.getDockId(), param1);
                if (fuelConsumption > 0) {
                    if (fuelConsumption > ship.getFuel()) {
                        player.tell(
                                MessageKey.YOUR_SHIP_CANNOT_TELEPORT_BECAUSE_IT_DOES_NOT_HAVE_ENOUGH_FUEL_FOR_THE_TRIP);
                        return;
                    }

                    ship.setFuel(ship.getFuel() - fuelConsumption);
                }

                ship.executePath(dst);
                break;
            }
        }
    }
}
