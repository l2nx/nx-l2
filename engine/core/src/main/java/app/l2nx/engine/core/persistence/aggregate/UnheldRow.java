/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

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

    /**
     * A write whose row may lack what the database refuses of it.
     *
     * @param with writes a row of this kind
     * @param bases rows that give what the database does not take, best first; none when a lesser row makes no sense
     * @param givenUp what the loop applies when nothing of the row was written
     */
    record Refusable<R>(R row, Function<R, Runnable> with, Supplier<List<R>> bases, Runnable givenUp) implements Write {
        @Override
        public Runnable write() {
            return with.apply(row);
        }
    }

    /** Runs on the task executor inside the linked save's transaction. */
    @FunctionalInterface
    interface Write {
        /** @return what the loop applies once the transaction committed, such as the version the row took */
        Runnable write();
    }
}
