/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.residences.function;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.IntSnapshot;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntConsumer;

/**
 * The functions of one residence by type. A function that leaves, removed or replaced, has its pending fee cancelled.
 */
@SingleWriter
public final class ResidenceFunctions<F extends AbstractResidenceFunction> {
    private final Int2ObjectOpenHashMap<F> byType = new Int2ObjectOpenHashMap<>();

    /**
     * @return the function of the type, {@code null} for none
     */
    public F get(int type) {
        WorldPartition.assertOwner();
        return byType.get(type);
    }

    /** Adds the function, replacing the one of its type. */
    public void put(F function) {
        WorldPartition.assertOwner();
        final F replaced = byType.put(function.getType(), function);
        if (replaced != null) {
            replaced.cancelFee();
        }
    }

    public void remove(int type) {
        WorldPartition.assertOwner();
        final F removed = byType.remove(type);
        if (removed != null) {
            removed.cancelFee();
        }
    }

    /** Walks a copy of the types, so the action may remove functions. */
    public void forEachType(IntConsumer action) {
        WorldPartition.assertOwner();
        try (IntSnapshot types = ScratchBuffers.intSnapshot(byType.keySet())) {
            for (int i = 0; i < types.size(); i++) {
                action.accept(types.getInt(i));
            }
        }
    }

    public <R> List<R> rows(Function<F, R> row) {
        WorldPartition.assertOwner();
        final List<R> rows = new ArrayList<>(byType.size());
        byType.values().forEach(function -> rows.add(row.apply(function)));
        return rows;
    }
}
