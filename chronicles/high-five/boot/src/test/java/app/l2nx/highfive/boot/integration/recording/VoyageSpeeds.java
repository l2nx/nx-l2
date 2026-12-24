/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.vehicle.AirShipManager;
import app.l2nx.highfive.vehicle.Passengers;
import app.l2nx.highfive.vehicle.VehiclePathPoint;
import app.l2nx.highfive.vehicle.Voyages;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** What a ship costs the world: a step of its way, and all its passengers put ashore. */
public final class VoyageSpeeds {
    private static final int SPEED = 280;
    private static final int WARM_UP = 400;
    private static final int STEPS = 400;
    private static final Duration STEP = Duration.ofMillis(100);

    private static final Location FROM = new Location(-160_000, 240_000, 500);
    private static final Location TO = new Location(-190_000, 240_000, 500);
    private static final Location ASHORE = new Location(-150_000, 246_000, 500);

    private VoyageSpeeds() {}

    public static String measure(RecordedFight fight, int passengers) {
        final String[] result = new String[1];
        VoyageStage.sail(fight, voyages -> {
            final Vehicle[] ship = new Vehicle[1];
            fight.act(() -> {
                ship[0] = voyages.take(
                        AirShipManager.getInstance().getNewAirShip(FROM.getX(), FROM.getY(), FROM.getZ(), 0));
                ship[0].setOustLoc(ASHORE);
            });
            for (int i = 0; i < passengers; i++) {
                final String name = "passenger" + i;
                fight.act(() -> Passengers.board(ship[0], voyages.player(name, PlayerClass.WARRIOR, FROM)));
            }
            fight.play(Duration.ofSeconds(5));
            fight.act(() -> Voyages.follow(
                    ship[0],
                    new VehiclePathPoint[] {new VehiclePathPoint(TO.getX(), TO.getY(), TO.getZ(), SPEED, 2_000)}));
            for (int i = 0; i < WARM_UP; i++) {
                fight.play(STEP);
            }
            final List<Long> steps = new ArrayList<>();
            for (int i = 0; i < STEPS; i++) {
                final long started = System.nanoTime();
                fight.play(STEP);
                steps.add(System.nanoTime() - started);
            }
            fight.require("the ship is under way", ship[0]::isMoving);
            final long started = System.nanoTime();
            fight.act(() -> Passengers.putAllAshore(ship[0], () -> {}));
            final long ashore = System.nanoTime() - started;
            Collections.sort(steps);
            result[0] = "step %d us, slowest %d us, ashore %d us"
                    .formatted(steps.get(steps.size() / 2) / 1_000, steps.getLast() / 1_000, ashore / 1_000);
        });
        return result[0];
    }
}
