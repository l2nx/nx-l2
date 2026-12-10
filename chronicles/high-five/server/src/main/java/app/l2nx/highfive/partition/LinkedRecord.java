/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.persistence.aggregate.UnheldRow;
import java.util.List;
import lombok.EqualsAndHashCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;

/**
 * A record no aggregate holds that the world writes itself (a castle's treasury, a bid). Inside a move or an uncommitted
 * linked save it commits with that save, so the move's other end never stands without it; the last linked write wins.
 */
@Slf4j
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public final class LinkedRecord implements UnheldRow {
    @EqualsAndHashCode.Include
    private final String record;

    @EqualsAndHashCode.Include
    private final Object key;

    private final Runnable write;

    private LinkedRecord(String record, Object key, Runnable write) {
        this.record = record;
        this.key = key;
        this.write = write;
    }

    /**
     * Commits with the enclosing move or linked save, otherwise at once.
     *
     * @param key equal for every write of the same row
     * @param write the row as memory holds it now, taken when called; it may run on the task executor inside the linked
     *     save's transaction, so it reads nothing of the world
     */
    public static void write(String record, Object key, Runnable write) {
        WorldPartition.checkOwner();
        if (WorldPartition.writeBehind().linkUnheld(List.of(), new LinkedRecord(record, key, write))) {
            return;
        }
        try {
            write.run();
        } catch (DataAccessException e) {
            log.error("Could not write {} {}", record, key, e);
        }
    }

    @Override
    public Write freeze(boolean reconcile) {
        return () -> {
            write.run();
            return () -> {};
        };
    }
}
