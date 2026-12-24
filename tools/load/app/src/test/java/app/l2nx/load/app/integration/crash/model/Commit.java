/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.time.Instant;
import java.util.List;
import lombok.Builder;

/** @param number counts the transactions of a stream from 1, in commit order */
@Builder(toBuilder = true)
public record Commit(int number, long transactionId, Instant at, List<RowChange> changes, List<StreamMark> marks) {
    public Commit {
        changes = List.copyOf(changes);
        marks = List.copyOf(marks);
    }
}
