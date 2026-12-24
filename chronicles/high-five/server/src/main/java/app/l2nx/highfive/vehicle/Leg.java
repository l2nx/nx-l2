/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import app.l2nx.engine.geo.GeoPoint;
import lombok.Builder;

/**
 * A straight line at one speed, by game time.
 *
 * @param length in units
 * @param speed in units a second
 */
@Builder(toBuilder = true)
record Leg(GeoPoint from, GeoPoint to, double length, double speed, long startedAt, long endsAt) {
    private static final double MILLIS = 1_000;

    /** It ends with a step of the vehicle, so that the next one begins where every client has seen this one end. */
    static Leg of(GeoPoint from, GeoPoint to, double speed, long now) {
        final double flat = Math.hypot((double) to.x() - from.x(), (double) to.y() - from.y());
        final double length = Math.hypot(flat, (double) to.z() - from.z());
        final long steps = Math.max(1, (long) Math.ceil((length * MILLIS) / speed / Voyages.STEP_MILLIS));
        return Leg.builder()
                .from(from)
                .to(to)
                .length(length)
                .speed(speed)
                .startedAt(now)
                .endsAt(now + (steps * Voyages.STEP_MILLIS))
                .build();
    }

    GeoPoint at(long now) {
        final double part = ((now - startedAt) * speed) / MILLIS / length;
        if (now >= endsAt || part >= 1) {
            return to;
        }
        return new GeoPoint(
                (int) (from.x() + (((double) to.x() - from.x()) * part)),
                (int) (from.y() + (((double) to.y() - from.y()) * part)),
                (int) Math.round(from.z() + (((double) to.z() - from.z()) * part)));
    }
}
