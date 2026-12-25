/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

public sealed interface SaveOutcome {
    record Committed() implements SaveOutcome {}

    record Failed(Throwable cause) implements SaveOutcome {
        /** {@code false} while the database is away, or when the server stops waiting: no commit can be hidden behind it. */
        public boolean tried() {
            return !(cause instanceof AggregateWriter.NotTriedException);
        }
    }
}
