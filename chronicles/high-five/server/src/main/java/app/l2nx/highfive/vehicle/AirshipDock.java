/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.message.view.Movie;
import java.util.List;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * A dock of the airships of clans.
 *
 * @param zoneId a {@code ScriptZone}: an airship lies in the dock while it is inside
 * @param mapId the map its destinations are shown on
 * @param summonedAt where a summoned airship appears, to come in along {@code arrival}
 * @param departure the way out, which the way to every destination begins with
 * @param ashore where its passengers get off
 * @param landing what the passengers of an airship that comes in are shown
 * @param destinations the first one is for an airship that only leaves
 */
@Builder
public record AirshipDock(
        int zoneId,
        int mapId,
        Location summonedAt,
        List<VehiclePathPoint> arrival,
        List<VehiclePathPoint> departure,
        Location ashore,
        Movie landing,
        List<Destination> destinations) {
    VehiclePathPoint[] arrivalWay() {
        return arrival.toArray(VehiclePathPoint[]::new);
    }

    VehiclePathPoint[] departureWay() {
        return departure.toArray(VehiclePathPoint[]::new);
    }

    VehiclePathPoint[] wayTo(Destination destination) {
        final Location goal = destination.goal();
        // Without a speed it is a teleport.
        return Stream.concat(
                        departure.stream(),
                        Stream.of(new VehiclePathPoint(goal.getX(), goal.getY(), goal.getZ(), 0, 0)))
                .toArray(VehiclePathPoint[]::new);
    }

    public record Destination(Location goal, int fuel) {}
}
