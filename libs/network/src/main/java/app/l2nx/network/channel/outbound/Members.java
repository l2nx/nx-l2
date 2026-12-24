/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import java.util.Arrays;
import java.util.function.BooleanSupplier;

/**
 * An array without an order: the last one takes the place of one that leaves. To move the others up would read a
 * reference to each of them, and after a garbage collection ZGC mends every reference at its first read: in a crowd of
 * 2,500 that made the exit of one player 50 ms long.
 */
public final class Members<T> {
    private T[] array;
    private int size;
    // Null when nobody else reads the array. Until it is true, only what lies behind the members may change.
    private BooleanSupplier readToTheEnd;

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
            readToTheEnd = null;
        }
        array[size++] = member;
    }

    public void remove(int index) {
        // A copy reads all of them, so only if it must be.
        if (readToTheEnd != null && !readToTheEnd.getAsBoolean()) {
            array = array.clone();
        }
        readToTheEnd = null;
        array[index] = array[--size];
        array[size] = null;
    }

    /** The first {@link #size()} are the members. To read it later, say so by {@link #lentUntil}. */
    public T[] array() {
        return array;
    }

    /**
     * Only the last reader is remembered, so all of them have to read one after another on one thread, in the order
     * they were named here: when the last one is through, so are those before it.
     *
     * @param readToTheEnd true once this reader has read the {@link #array()} of now
     */
    public void lentUntil(BooleanSupplier readToTheEnd) {
        this.readToTheEnd = readToTheEnd;
    }

    public T[] copy() {
        return Arrays.copyOf(array, size);
    }
}
