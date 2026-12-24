/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns.view;

import app.l2nx.highfive.repository.sevensigns.model.SevenSignsPeriod;
import app.l2nx.highfive.sevensigns.Cabal;
import lombok.Builder;

/**
 * How the sides stand, and what the viewer gave to one of them.
 *
 * @param seal the viewer votes for, 0 for none
 * @param ancientAdena the viewer may collect
 */
@Builder(toBuilder = true)
public record StandingsShown(
        SevenSignsPeriod period,
        int cycle,
        Cabal side,
        int seal,
        long stones,
        long ancientAdena,
        Standing dusk,
        Standing dawn)
        implements SevenSignsPage {
    /** @param percent of the points of both sides */
    @Builder(toBuilder = true)
    public record Standing(long stones, long festivals, long total, int percent) {}
}
