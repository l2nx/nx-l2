/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed.place;

import app.l2nx.load.bot.model.Position;
import java.util.List;
import java.util.random.RandomGenerator;
import lombok.Builder;

/** @param walks points around the centre the server lets a character stand on and walk to from there */
@Builder(toBuilder = true)
public record HuntingPlace(Position center, List<Position> walks) {
    public HuntingPlace {
        walks = List.copyOf(walks);
    }

    /** The server answers an order to the place a character stands on with a stop, so it would count as a timeout. */
    public static Position another(List<Position> walks, Position here, RandomGenerator random) {
        final int drawn = random.nextInt(walks.size());
        final Position place = walks.get(drawn);
        return place.x() == here.x() && place.y() == here.y() ? walks.get((drawn + 1) % walks.size()) : place;
    }
}
