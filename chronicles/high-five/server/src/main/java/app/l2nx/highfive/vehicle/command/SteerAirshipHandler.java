/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
import app.l2nx.highfive.vehicle.Helms;
import app.l2nx.highfive.vehicle.Steering;
import app.l2nx.highfive.vehicle.VehiclePathPoint;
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

        final Vehicle ship = player.getAirShip();
        if (command.steering() instanceof Steering.Teleport(int number)) {
            teleport(player, ship, number);
        } else if (Helms.canBeSteered(ship)) {
            steer(ship, command.steering());
        }
    }

    private static void steer(Vehicle ship, Steering steering) {
        final int z = ship.getZ();
        switch (steering) {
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
            case Steering.Teleport _ -> throw new IllegalStateException("A teleport starts from a dock");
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
        if (!ship.isInDock() || ship.isMoving()) {
            return;
        }

        final AirShipManager airships = AirShipManager.getInstance();
        final VehiclePathPoint[] way = airships.getTeleportDestination(ship.getDockId(), number);
        if (way == null) {
            return;
        }

        final int fuel = airships.getFuelConsumption(ship.getDockId(), number);
        if (fuel > ship.helm().fuel()) {
            captain.tell(MessageKey.YOUR_SHIP_CANNOT_TELEPORT_BECAUSE_IT_DOES_NOT_HAVE_ENOUGH_FUEL_FOR_THE_TRIP);
            return;
        }

        if (fuel > 0) {
            Helms.setFuel(ship, ship.helm().fuel() - fuel);
        }
        Voyages.follow(ship, way);
    }
}
