/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.VehiclePathPoint;
import app.l2nx.highfive.entity.actor.instance.AirShip;
import app.l2nx.highfive.managers.AirShipManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.vehicle.Steering;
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

        if (!player.isInAirShip() || !player.getAirShip().isCaptain(player)) {
            return;
        }

        final AirShip ship = player.getAirShip();
        if (command.steering() instanceof Steering.Teleport(int number)) {
            teleport(player, ship, number);
        } else if (ship.canBeControlled()) {
            steer(ship, command.steering());
        }
    }

    private static void steer(AirShip ship, Steering steering) {
        final int z = ship.getZ();
        switch (steering) {
            case Steering.Course(int x, int y) -> {
                if (x < World.GRACIA_MAX_X) {
                    ship.getAI().setIntentionMoveTo(new Location(x, y, z));
                }
            }
            case Steering.Stop() -> ship.getAI().setIntentionActive();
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
            case Steering.Teleport _ -> throw new IllegalStateException("A teleport starts from a dock");
        }
    }

    private static void changeHeight(AirShip ship, int z) {
        ship.getAI().setIntentionMoveTo(new Location(ship.getX(), ship.getY(), z));
    }

    private static void teleport(Player captain, AirShip ship, int number) {
        if (!ship.isInDock() || ship.isMoving()) {
            return;
        }

        final AirShipManager airships = AirShipManager.getInstance();
        final VehiclePathPoint[] way = airships.getTeleportDestination(ship.getDockId(), number);
        if (way == null) {
            return;
        }

        final int fuel = airships.getFuelConsumption(ship.getDockId(), number);
        if (fuel > ship.getFuel()) {
            captain.tell(MessageKey.YOUR_SHIP_CANNOT_TELEPORT_BECAUSE_IT_DOES_NOT_HAVE_ENOUGH_FUEL_FOR_THE_TRIP);
            return;
        }

        if (fuel > 0) {
            ship.setFuel(ship.getFuel() - fuel);
        }
        ship.executePath(way);
    }
}
