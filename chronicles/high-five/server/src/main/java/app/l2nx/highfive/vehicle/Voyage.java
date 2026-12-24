/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.concurrent.ScheduledFuture;

/** Where a vehicle is under way to; {@link Voyages} changes it. */
@SingleWriter
public final class Voyage {
    private static final VehiclePathPoint[] NOWHERE = {};

    private VehiclePathPoint[] way = NOWHERE;
    private int next;
    private Leg leg;
    private long steppedAt;
    private ScheduledFuture<?> steps;
    private Runnable timetable;

    public boolean isUnderWay() {
        WorldPartition.assertOwner();
        return leg != null;
    }

    /** Whether it sails along given points, and not where its captain has sent it. */
    public boolean followsAWay() {
        WorldPartition.assertOwner();
        return way.length > 0;
    }

    /** @return the end of its leg, {@code null} for a vehicle that lies still */
    public GeoPoint destination() {
        WorldPartition.assertOwner();
        return leg == null ? null : leg.to();
    }

    Leg leg() {
        return leg;
    }

    long steppedAt() {
        return steppedAt;
    }

    void stepped(long now) {
        steppedAt = now;
    }

    void follow(VehiclePathPoint[] points) {
        way = points;
        next = 0;
    }

    /** @return {@code null} behind the last one */
    VehiclePathPoint nextPoint() {
        return next < way.length ? way[next++] : null;
    }

    void sail(Leg begun) {
        leg = begun;
        steppedAt = begun.startedAt();
    }

    /** @return {@code null} for a ship that sails by none */
    Runnable timetable() {
        return timetable;
    }

    void keep(Runnable kept) {
        timetable = kept;
    }

    boolean isStepping() {
        return steps != null;
    }

    void step(ScheduledFuture<?> scheduled) {
        steps = scheduled;
    }

    void end() {
        way = NOWHERE;
        leg = null;
        if (steps != null) {
            steps.cancel(false);
            steps = null;
        }
    }
}
