/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.period;

public enum PeriodKind {
    /** The day that began with the last daily reset; it has no end of its own. */
    DAILY_RESET,
    /** Only its end is known. */
    FISHING_CHAMPIONSHIP,
    /** The next one, or the one that runs. */
    UNDERGROUND_COLISEUM
}
