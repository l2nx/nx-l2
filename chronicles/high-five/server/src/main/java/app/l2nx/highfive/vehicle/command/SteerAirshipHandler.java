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
package app.l2nx.highfive.vehicle.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.vehicle.AirShipManager;
import app.l2nx.highfive.vehicle.AirshipDock;
import app.l2nx.highfive.vehicle.Helms;
import app.l2nx.highfive.vehicle.Steering;
import app.l2nx.highfive.vehicle.Voyages;
import org.springframework.stereotype.Component;

@Component
class SteerAirshipHandler implements ContextCommandHandler<Player, SteerAirship> {
    private static final int HEIGHT_STEP = 300;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, SteerAirship command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.DECK)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (!Helm.isHeldBy(player)) {
            return;
        }

        final Vehicle ship = Vehicle.of(player);
        final int z = ship.getZ();
        switch (command.steering()) {
            case Steering.Teleport(int number) -> teleport(player, ship, number);
            case Steering _ when !Helms.canBeSteered(ship) -> {}
            case Steering.Course(int x, int y) -> {
                if (isOverGracia(x, y)) {
                    Voyages.steer(ship, x, y, z);
                }
            }
            case Steering.Stop() -> Voyages.stop(ship);
            case Steering.Rise() -> {
                if (z < World.GRACIA_MAX_Z) {
                    changeHeight(ship, Math.min(z + HEIGHT_STEP, World.GRACIA_MAX_Z));
                }
            }
            case Steering.Sink() -> {
                if (z > World.GRACIA_MIN_Z) {
                    changeHeight(ship, Math.max(z - HEIGHT_STEP, World.GRACIA_MIN_Z));
                }
            }
        }
    }

    private static boolean isOverGracia(int x, int y) {
        return (x > World.WORLD_X_MIN)
                && (x < World.GRACIA_MAX_X)
                && (y > World.WORLD_Y_MIN)
                && (y < World.WORLD_Y_MAX);
    }

    private static void changeHeight(Vehicle ship, int z) {
        Voyages.steer(ship, ship.getX(), ship.getY(), z);
    }

    private static void teleport(Player captain, Vehicle ship, int number) {
        if (!ship.isInDock() || ship.isMoving() || ship.waitsForPassengers()) {
            return;
        }

        final AirShipManager airships = AirShipManager.getInstance();
        final AirshipDock.Destination destination =
                airships.destination(ship.getDockId(), number).orElse(null);
        if (destination == null) {
            return;
        }

        final int fuel = destination.fuel();
        if (fuel > ship.helm().fuel()) {
            captain.tell(MessageKey.YOUR_SHIP_CANNOT_TELEPORT_BECAUSE_IT_DOES_NOT_HAVE_ENOUGH_FUEL_FOR_THE_TRIP);
            return;
        }

        if (fuel > 0) {
            Helms.setFuel(ship, ship.helm().fuel() - fuel);
        }
        Voyages.follow(ship, airships.wayTo(ship.getDockId(), destination));
    }
}
