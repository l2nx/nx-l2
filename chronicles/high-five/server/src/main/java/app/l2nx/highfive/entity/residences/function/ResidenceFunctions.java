/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.residences.function;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.IntSnapshot;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.LongFunction;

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

    /**
     * What a paid order makes of the functions: one is added, takes the place of a cheaper one, is turned down, or is
     * removed by level and lease 0.
     *
     * @param endingAt makes the function by the end of the period the order pays for: saved apart from the fee, the
     *     period would be asked for again after a crash between the two saves
     */
    public void change(int type, int level, int lease, long rate, boolean added, LongFunction<F> endingAt) {
        WorldPartition.assertOwner();
        if (!added && (level == 0) && (lease == 0)) {
            remove(type);
        } else if (added || (lease > byType.get(type).getLease())) {
            put(endingAt.apply(ClockBridge.wallMillis() + rate));
        } else {
            byType.get(type).change(level, lease);
        }
    }

    /**
     * The fee commits together with the function it pays for.
     *
     * @return {@code false} when the player cannot pay; nothing has changed then
     */
    public static boolean payFor(Player payer, long fee, UUID residenceAggregateId, Runnable change) {
        WorldPartition.assertOwner();
        return WorldPartition.writeBehind().move(() -> {
            if (!Items.charge(ItemProcessType.FEE, payer, Inventory.ADENA_ID, fee, null)) {
                return false;
            }
            change.run();
            WorldPartition.writeBehind().join(residenceAggregateId);
            return true;
        });
    }
}
