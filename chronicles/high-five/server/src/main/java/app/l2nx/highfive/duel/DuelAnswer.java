/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.duel;

public enum DuelAnswer {
    ACCEPTED,
    DECLINED,
    /** The client declines every challenge by itself. */
    REFUSES_ALL
}
