/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import app.l2nx.highfive.entity.actor.Vehicle;
import java.time.Duration;

/** What a ship does at one point of its round. The next step comes when the way it was sent along is over, or after a pause. */
@FunctionalInterface
public interface TimetableStep {
    /**
     * @param refused how many times in a row the step was not possible yet
     * @return {@code false} when it is not possible yet; the step has then set the time of the next try
     */
    boolean take(Vehicle ship, int refused);

    default TimetableStep thenAfter(Duration pause) {
        return (ship, refused) -> {
            if (!take(ship, refused)) {
                return false;
            }
            Voyages.callTimetable(ship, (int) pause.toMillis());
            return true;
        };
    }
}
