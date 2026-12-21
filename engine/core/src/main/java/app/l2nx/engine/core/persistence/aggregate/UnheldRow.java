/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.UUID;

/**
 * A row no registered aggregate holds, such as an item of a container without a loaded holder. Equal rows are written
 * once per linked save, the one linked last, so equality is by the row written. Owning loop only, except {@link Write}.
 */
public interface UnheldRow {
    /** Equal rows return the same id. */
    UUID id();

    /**
     * @param reconcile the last linked save of the row failed, maybe after its commit went through: the write takes the
     *     stored version first, and memory wins
     * @return {@code null} when the row has nothing to write here, as when a loaded character holds it again
     */
    Write freeze(boolean reconcile);

    /** Runs on the task executor inside the linked save's transaction. */
    @FunctionalInterface
    interface Write {
        /** @return what the loop applies once the transaction committed, such as the version the row took */
        Runnable write();
    }
}
