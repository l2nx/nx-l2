/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

public enum CommitMode {
    /** {@code synchronous_commit = off}: a database crash may lose a fraction of a second of these saves. */
    PERIODIC,
    /** Logout, unload and shutdown: the character leaves memory, so the save must be durable. */
    SYNCHRONOUS
}
