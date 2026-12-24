/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.model;

/** What a player can be invited to. */
public enum Union {
    CLAN,
    ALLIANCE,
    /** Gone with a logout, unlike the others. */
    PARTY
}
