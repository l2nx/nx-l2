/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns;

import app.l2nx.highfive.sevensigns.view.SealForecastShown.Reason;
import app.l2nx.highfive.sevensigns.view.SealForecastShown.Seal;

/** Whose a seal is once a competition is over: that of the winner or of its owner, if enough of them voted for it. */
public final class SealRule {
    /** What part of a side has to vote for a seal to keep it. */
    public static final int PERCENT_TO_KEEP = 10;
    /** What part of a side has to vote for a seal to take it. */
    public static final int PERCENT_TO_TAKE = 35;

    private SealRule() {}

    /**
     * @param winner {@link Cabal#NONE} for a tie
     * @param dusk how many percent of the side voted for the seal, like {@code dawn}
     */
    public static Seal next(int seal, Cabal owner, Cabal winner, int dusk, int dawn) {
        if ((winner != Cabal.NONE) && (winner != owner) && (of(winner, dusk, dawn) >= PERCENT_TO_TAKE)) {
            return new Seal(seal, winner, Reason.TAKEN);
        }
        if ((owner != Cabal.NONE) && (of(owner, dusk, dawn) >= PERCENT_TO_KEEP)) {
            return new Seal(seal, owner, Reason.KEPT);
        }
        final Reason nobody = winner == Cabal.NONE ? Reason.TIE : owner == Cabal.NONE ? Reason.NOT_TAKEN : Reason.LOST;
        return new Seal(seal, Cabal.NONE, nobody);
    }

    private static int of(Cabal side, int dusk, int dawn) {
        return side == Cabal.DUSK ? dusk : dawn;
    }
}
