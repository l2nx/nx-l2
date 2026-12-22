/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

public enum PartyAnswer {
    ACCEPTED,
    DECLINED,
    /** By the client itself: its player takes no invitations. */
    REFUSES_ALL
}
