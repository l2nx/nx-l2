/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import java.util.Map;
import java.util.Optional;

/** Points of the PC cafe are paid for time in the game, so nobody has more of them than periods that have passed. */
final class CafeLaws {
    static final int PERIOD_SECONDS = 1;
    static final int POINTS = 10;

    private static final String CHARACTERS = "game.characters";

    private long most;
    private String violation;

    void accept(Commit commit) {
        for (RowChange change : commit.changes()) {
            if (!change.table().equals(CHARACTERS) || change.kind() == RowChange.Kind.DELETE) {
                continue;
            }
            final Map<String, String> row = change.columns();
            final long points = Long.parseLong(row.get("pc_cafe_points"));
            final long seconds = Long.parseLong(row.get("online_time_s"));
            most = Math.max(most, points);
            if (violation == null && points > seconds / PERIOD_SECONDS * POINTS) {
                violation = "Commit %d (transaction %d): %s has %d points for %d seconds"
                        .formatted(commit.number(), commit.transactionId(), row.get("name"), points, seconds);
            }
        }
    }

    /** The most points anybody had. */
    long most() {
        return most;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }
}
