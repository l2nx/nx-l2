/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import java.util.Arrays;

/**
 * An array without an order: the last one takes the place of one that leaves. To move the others up would read a
 * reference to each of them, and after a garbage collection ZGC mends every reference at its first read: in a crowd of
 * 2,500 that made the exit of one player 50 ms long.
 */
public final class Members<T> {
    private T[] array;
    private int size;
    // Somebody still reads the array, so only what lies behind its members may change.
    private boolean read;

    /** @param array filled up to {@code size}; it belongs to the members from now on */
    public Members(T[] array, int size) {
        this.array = array;
        this.size = size;
    }

    public int size() {
        return size;
    }

    public T get(int index) {
        return array[index];
    }

    public void add(T member) {
        if (size == array.length) {
            // By a quarter: in a crowd of n there are n of these, and half empty they would be a third of its memory.
            array = Arrays.copyOf(array, size + size / 4 + 1);
            read = false;
        }
        array[size++] = member;
    }

    public void remove(int index) {
        if (read) {
            array = array.clone();
            read = false;
        }
        array[index] = array[--size];
        array[size] = null;
    }

    /** @return the array to read later: its first {@link #size()} do not change any more */
    public T[] handOver() {
        read = true;
        return array;
    }

    public T[] copy() {
        return Arrays.copyOf(array, size);
    }
}
