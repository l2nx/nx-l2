/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns.view;

import app.l2nx.highfive.repository.sevensigns.model.SevenSignsPeriod;
import app.l2nx.highfive.sevensigns.Cabal;
import java.util.List;

/** Whose the seals are, and how many of each side vote for them. */
public record SealVotesShown(SevenSignsPeriod period, List<Seal> seals) implements SevenSignsPage {
    /** @param duskPercent of the members of the side, like {@code dawnPercent} */
    public record Seal(int number, Cabal owner, int duskPercent, int dawnPercent) {}
}
