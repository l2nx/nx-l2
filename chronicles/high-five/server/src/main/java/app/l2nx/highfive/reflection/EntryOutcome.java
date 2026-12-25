/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

/** What has become of a group at the entrance. */
public enum EntryOutcome {
    /** They are in a reflection of their own: what the entry costs is taken now. */
    NEW,
    /** The leader is back in the one it belonged to. */
    RETURNED,
    /** Everybody is where they were, and has been told why. */
    REFUSED
}
