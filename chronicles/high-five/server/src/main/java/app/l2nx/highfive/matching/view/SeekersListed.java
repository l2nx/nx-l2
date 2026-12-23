/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** One page of the players who look for a party. */
public record SeekersListed(int total, List<SeekingPlayer> players) implements ViewEvent {
    public SeekersListed {
        players = List.copyOf(players);
    }
}
