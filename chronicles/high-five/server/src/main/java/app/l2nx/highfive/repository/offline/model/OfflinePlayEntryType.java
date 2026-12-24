/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.offline.model;

/** What is kept of a character that plays without its client, beside its settings of auto play. */
public enum OfflinePlayEntryType {
    /** The character plays: it comes back after a restart. A flag without a target. */
    PLAYING,
    ACTIVE_SOULSHOT,
    /** A flag without a target. */
    CUSTOM_AUTO_POTION_SYSTEM
}
