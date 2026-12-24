/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.repository.sevensigns.model.SevenSignsPeriod;
import app.l2nx.highfive.sevensigns.view.SealForecastShown.Reason;

/** The system messages the window of the Seven Signs names by their number, the same in both clients. */
public final class SevenSignsNumbers {
    private SevenSignsNumbers() {}

    public static int of(SevenSignsPeriod period) {
        return switch (period) {
            case COMP_RECRUITING -> 1_183;
            case COMPETITION -> 1_176;
            case COMP_RESULTS -> 1_184;
            case SEAL_VALIDATION -> 1_177;
        };
    }

    public static int endOf(SevenSignsPeriod period) {
        return switch (period) {
            case COMP_RECRUITING, COMP_RESULTS -> 1_287;
            case COMPETITION, SEAL_VALIDATION -> 1_286;
        };
    }

    public static int of(Reason reason) {
        return switch (reason) {
            case KEPT -> 1_289;
            case TAKEN -> 1_290;
            case LOST -> 1_291;
            case NOT_TAKEN -> 1_292;
            case TIE -> 1_294;
        };
    }
}
