/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.olympiad;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.olympiad.CompetitionType;
import app.l2nx.highfive.partition.WorldFact;
import java.util.List;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * A match of the Olympiad has come to its end. One that was called off, or to which a side did not come, is none. Only players who are
 * in the game are named.
 *
 * @param tied everybody of a match without a winner
 */
@Builder(toBuilder = true)
public record OlympiadMatchFought(CompetitionType type, List<Player> winners, List<Player> losers, List<Player> tied)
        implements WorldFact {
    public List<Player> fighters() {
        return Stream.of(winners, losers, tied).flatMap(List::stream).toList();
    }
}
