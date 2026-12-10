/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.Map;
import java.util.Set;

/** Reads the rows one part holds in the database; runs inside the save's transaction, on the task executor. */
@FunctionalInterface
public interface PartReader<K, R> {
    /** @param held the keys memory holds and those it destroyed, for rows another aggregate may still own there */
    Map<K, R> read(Set<K> held);
}
