/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns.view;

import app.l2nx.highfive.repository.sevensigns.model.SevenSignsPeriod;
import app.l2nx.highfive.sevensigns.Cabal;
import java.util.List;

/**
 * Whose the seals would be if the competition ended now.
 *
 * @param winner {@link Cabal#NONE} for a tie
 */
public record SealForecastShown(SevenSignsPeriod period, Cabal winner, List<Seal> seals) implements SevenSignsPage {
    public record Seal(int number, Cabal owner, Reason reason) {}

    public enum Reason {
        /** Nobody wins, and too few vote to keep the seal. */
        TIE,
        /** Its owner keeps it. */
        KEPT,
        /** Too few vote to keep it. */
        LOST,
        /** The winner takes it. */
        TAKEN,
        /** It has no owner, and too few vote to take it. */
        NOT_TAKEN
    }
}
