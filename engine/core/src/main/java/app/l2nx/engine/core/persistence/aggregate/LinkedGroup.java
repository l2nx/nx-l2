/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import app.l2nx.engine.core.persistence.ScheduledRetry;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.util.backoff.BackOffExecution;

/** The aggregates and unheld rows of moves that have to commit together, from the first of these moves to that commit. */
final class LinkedGroup {
    final Set<UUID> members = new LinkedHashSet<>();
    final Set<UnheldRow> unheld = new LinkedHashSet<>();
    final List<Consumer<SaveOutcome>> waiters = new ArrayList<>();
    final List<Runnable> afterWrite = new ArrayList<>();
    /** Before the write: whose in-flight marks are this group's, and what it has of them. */
    final Set<UUID> held = new HashSet<>();

    final Map<UUID, LinkedMember> taken = new LinkedHashMap<>();
    int takes;
    BackOffExecution pauses = ScheduledRetry.pauses();
    long linkedAt;
    long notBefore;
    boolean timer;
    boolean requested;
    boolean waiting;
    boolean writing;
    boolean committed;
    boolean reconcile;
    LinkedGroup mergedInto;

    LinkedGroup(long linkedAt) {
        this.linkedAt = linkedAt;
    }

    LinkedGroup resolve() {
        LinkedGroup group = this;
        while (group.mergedInto != null) {
            group = group.mergedInto;
        }
        return group;
    }
}
