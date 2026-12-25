/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import app.l2nx.highfive.entity.actor.Vehicle;
import java.util.List;
import lombok.RequiredArgsConstructor;

/** The steps of a ship one after another, and after the last one from the beginning. */
@RequiredArgsConstructor
final class Timetable implements Runnable {
    private final Vehicle ship;
    private final List<TimetableStep> steps;

    private int next;
    private int refused;

    @Override
    public void run() {
        if (steps.get(next).take(ship, refused)) {
            next = (next + 1) % steps.size();
            refused = 0;
        } else {
            refused++;
        }
    }
}
