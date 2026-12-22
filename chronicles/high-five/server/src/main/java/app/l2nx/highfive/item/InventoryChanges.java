/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.view.InventoryChanged.Change;
import app.l2nx.highfive.item.view.InventoryChanged.Kind;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

/**
 * The items of one inventory that differ from what its client shows. The kind of a change follows from what the client
 * has and what the inventory holds, so an item that came and went again is no change.
 */
@SingleWriter
public final class InventoryChanges {
    // By handle, since the client was last told; empty most of the time.
    private final Int2ObjectLinkedOpenHashMap<Note> notes = new Int2ObjectLinkedOpenHashMap<>(0);

    /**
     * @param known whether the client has the item
     * @param worn whether the client shows it worn
     * @param gone the item as it left the inventory, {@code null} while it is there
     */
    private record Note(boolean known, boolean worn, ItemView gone) {}

    public void comes(Item item) {
        WorldPartition.assertOwner();
        final Note note = notes.get(item.getObjectId());
        notes.put(
                item.getObjectId(),
                note == null ? new Note(false, false, null) : new Note(note.known(), note.worn(), null));
    }

    /** Before the item changes: the client still shows it as it is here. */
    public void willDiffer(Item item) {
        WorldPartition.assertOwner();
        if (!notes.containsKey(item.getObjectId())) {
            notes.put(item.getObjectId(), new Note(true, item.isEquipped(), null));
        }
    }

    /** Before the item leaves: a moment later it has another owner or no count. */
    public void leaves(Item item) {
        WorldPartition.assertOwner();
        final Note note = notes.get(item.getObjectId());
        final boolean worn = note == null ? item.isEquipped() : note.worn();
        // Kept also for an item the client never had: its removal still changes it, and must not look like a new note.
        notes.put(
                item.getObjectId(),
                new Note(
                        (note == null) || note.known(),
                        worn,
                        ItemViews.of(item).toBuilder().worn(worn).build()));
    }

    /** @return whether the client is still to be told of the item */
    public boolean isNoted(Item item) {
        WorldPartition.assertOwner();
        return notes.containsKey(item.getObjectId());
    }

    /** The client shows the item as it is. */
    public void forget(Item item) {
        WorldPartition.assertOwner();
        notes.remove(item.getObjectId());
    }

    public void forgetAll() {
        WorldPartition.assertOwner();
        notes.clear();
    }

    /** @param held the item the inventory has under a handle */
    public List<Change> take(IntFunction<Item> held) {
        WorldPartition.assertOwner();
        final List<Change> changes = new ArrayList<>(notes.size());
        notes.int2ObjectEntrySet().fastForEach(entry -> {
            final Note note = entry.getValue();
            if (note.gone() == null) {
                changes.add(new Change(note.known() ? Kind.MODIFIED : Kind.ADDED, view(entry.getIntKey(), held)));
            } else if (note.known()) {
                changes.add(new Change(Kind.REMOVED, note.gone()));
            }
        });
        notes.clear();
        return changes;
    }

    private static ItemView view(int handle, IntFunction<Item> held) {
        try {
            return ItemViews.of(held.apply(handle));
        } catch (RuntimeException e) {
            throw new IllegalStateException("Item " + handle + " has a note and cannot be shown", e);
        }
    }
}
