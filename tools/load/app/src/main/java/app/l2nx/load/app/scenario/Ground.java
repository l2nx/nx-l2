/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import app.l2nx.load.bot.model.Position;
import java.util.List;
import java.util.random.RandomGenerator;

/** Where a crowd moves about. */
interface Ground {
    int WALK_MIN = 150;
    int WALK_MAX = 400;

    /** The goal of the next short walk. */
    Position step(Position here, RandomGenerator random);

    /** Flat and open: any point of it can be walked to. */
    static Ground ring(Position center, int radius) {
        return (here, random) -> {
            final double angle = random.nextDouble(2 * Math.PI);
            final double length = random.nextDouble(WALK_MIN, WALK_MAX);
            final double x = here.x() - center.x() + length * Math.cos(angle);
            final double y = here.y() - center.y() + length * Math.sin(angle);
            final double scale = Math.min(1, radius / Math.hypot(x, y));
            // Truncation rounds towards the centre, so a point pulled in stays inside.
            return center.toBuilder()
                    .x(center.x() + (int) (x * scale))
                    .y(center.y() + (int) (y * scale))
                    .build();
        };
    }

    /** Walls stand on it, so a walk leads to one of the points known to be good. */
    static Ground of(List<Position> points) {
        return (here, random) -> {
            Position goal = points.get(random.nextInt(points.size()));
            for (int i = 0; i < TRIES && !isNear(here, goal); i++) {
                goal = points.get(random.nextInt(points.size()));
            }
            return goal;
        };
    }

    /** One of a thousand points or two is nearly always near; the walk is a longer one otherwise. */
    int TRIES = 100;

    private static boolean isNear(Position here, Position goal) {
        final double distance = Math.hypot(goal.x() - here.x(), goal.y() - here.y());
        return distance >= WALK_MIN && distance <= WALK_MAX;
    }
}
