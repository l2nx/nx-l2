/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop.timer;

import java.util.Arrays;
import java.util.function.Consumer;

/**
 * A binary heap whose entries know their place in it, so one from the middle leaves in O(log n). The JDK's
 * {@code PriorityQueue} would search for it.
 */
final class TimerHeap {
    private TimerEntry[] entries = new TimerEntry[64];
    private int size;

    int size() {
        return size;
    }

    TimerEntry peek() {
        return entries[0];
    }

    void add(TimerEntry entry) {
        if (size == entries.length) {
            entries = Arrays.copyOf(entries, size * 2);
        }
        siftUp(size++, entry);
    }

    void remove(TimerEntry entry) {
        final int hole = entry.index;
        final TimerEntry last = entries[--size];
        entries[size] = null;
        entry.index = TimerEntry.NOT_PENDING;
        if (last != entry) {
            siftDown(hole, last);
            // The last entry may come from another branch and be earlier than the parent of the hole.
            siftUp(last.index, last);
        }
    }

    void forEach(Consumer<TimerEntry> action) {
        for (int i = 0; i < size; i++) {
            action.accept(entries[i]);
        }
    }

    private void siftUp(int from, TimerEntry entry) {
        int hole = from;
        while (hole > 0) {
            final int parent = (hole - 1) / 2;
            if (entry.compareTo(entries[parent]) >= 0) {
                break;
            }
            place(hole, entries[parent]);
            hole = parent;
        }
        place(hole, entry);
    }

    private void siftDown(int from, TimerEntry entry) {
        int hole = from;
        while (hole < size / 2) {
            int child = 2 * hole + 1;
            if (child + 1 < size && entries[child + 1].compareTo(entries[child]) < 0) {
                child++;
            }
            if (entry.compareTo(entries[child]) <= 0) {
                break;
            }
            place(hole, entries[child]);
            hole = child;
        }
        place(hole, entry);
    }

    private void place(int index, TimerEntry entry) {
        entries[index] = entry;
        entry.index = index;
    }
}
