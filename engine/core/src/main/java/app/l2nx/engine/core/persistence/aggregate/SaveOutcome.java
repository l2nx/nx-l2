/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

public sealed interface SaveOutcome {
    record Committed() implements SaveOutcome {}

    record Failed(Throwable cause) implements SaveOutcome {}
}
