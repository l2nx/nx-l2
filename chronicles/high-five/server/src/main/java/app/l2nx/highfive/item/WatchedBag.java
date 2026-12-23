/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.view.InventoryChanged.Change;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** What the client is not told yet of a bag it shows: single changes, or that it needs all items. */
@Slf4j
@SingleWriter
@RequiredArgsConstructor
public final class WatchedBag {
    private final Object holder;
    /** Asks for {@link #tell} in the replication phase. */
    private final Runnable mark;

    private final InventoryChanges changes = new InventoryChanges();
    private boolean watched;
    private boolean needsAll;

    /** The client gets all items, and from here on every change. */
    public void watch() {
        WorldPartition.assertOwner();
        changes.forgetAll();
        watched = true;
        showAll();
    }

    /** There is no client any more that shows the bag. */
    public void unwatch() {
        WorldPartition.assertOwner();
        changes.forgetAll();
        watched = false;
        needsAll = false;
    }

    /** Nothing before {@link #watch}, which shows them. */
    public void showAll() {
        WorldPartition.assertOwner();
        if (watched) {
            needsAll = true;
            mark.run();
        }
    }

    public boolean isWatched() {
        WorldPartition.assertOwner();
        return watched;
    }

    public void comes(Item item) {
        WorldPartition.assertOwner();
        if (watched) {
            changes.comes(item);
            mark.run();
        }
    }

    /** Before the item changes. */
    public void willDiffer(Item item) {
        WorldPartition.assertOwner();
        if (watched) {
            changes.willDiffer(item);
            mark.run();
        }
    }

    /** Before the item leaves. */
    public void leaves(Item item) {
        WorldPartition.assertOwner();
        if (watched) {
            changes.leaves(item);
            mark.run();
        }
    }

    public boolean isNoted(Item item) {
        WorldPartition.assertOwner();
        return changes.isNoted(item);
    }

    /** The client shows the item as it is. */
    public void forget(Item item) {
        WorldPartition.assertOwner();
        changes.forget(item);
    }

    public void forgetAll() {
        WorldPartition.assertOwner();
        changes.forgetAll();
    }

    /**
     * @param held the item the bag has under a handle
     * @param some gets the changes, if there are any
     * @param all runs after it when the client needs all items
     */
    public void tell(IntFunction<Item> held, Consumer<List<Change>> some, Runnable all) {
        WorldPartition.assertOwner();
        final List<Change> taken = take(held);
        final boolean everything = needsAll;
        // Until the events are out, a failure leaves the client behind: the next time it gets everything.
        needsAll = true;
        if (!taken.isEmpty()) {
            some.accept(taken);
        }
        if (everything) {
            all.run();
        }
        needsAll = false;
    }

    // One bad note must not cost the client every update until the next login.
    private List<Change> take(IntFunction<Item> held) {
        try {
            return changes.take(held);
        } catch (RuntimeException e) {
            log.error("The changes of the bag of {} are lost, the client gets all items instead", holder, e);
            changes.forgetAll();
            needsAll = true;
            return List.of();
        }
    }
}
