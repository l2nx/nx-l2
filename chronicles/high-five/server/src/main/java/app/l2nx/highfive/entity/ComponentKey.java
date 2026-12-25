/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.highfive.partition.WorldPartition;
import java.util.Objects;

/**
 * The only access to one feature component of world objects. The class that owns the component holds the key, privately
 * or in the {@code model} package of its slice, so other slices cannot reach the state.
 */
public final class ComponentKey<T> {
    /** A test of the build holds the number of keys well below it. */
    public static final int MOST = 4 * Long.SIZE;

    private static int numbered;

    private final Class<T> type;
    // Given with the first component, on the loop: a class with a key may be initialized on any thread. Until then no
    // object has one, which a bit of zero says as well.
    private int word;
    private long bit;

    private ComponentKey(Class<T> type) {
        this.type = type;
    }

    public static <T> ComponentKey<T> of(Class<T> type) {
        return new ComponentKey<>(type);
    }

    /** @return {@code null} when the object has no such component */
    @SuppressWarnings("unchecked") // Only attach writes, and it takes a T.
    public T get(WorldObject object) {
        WorldPartition.assertOwner();
        if (!isIn(object)) {
            return null;
        }
        final Object components = object.components;
        return (T) (areSeveral(components) ? ((Object[]) components)[placeIn(object)] : components);
    }

    /** Of a component every such object has, or that the caller has just seen. */
    public T require(WorldObject object) {
        final T component = get(object);
        if (component == null) {
            throw new IllegalStateException(object + " has no " + type.getSimpleName());
        }
        return component;
    }

    public void attach(WorldObject object, T component) {
        WorldPartition.assertOwner();
        Objects.requireNonNull(component);
        if (bit == 0) {
            number(numbered++);
        }
        final Object before = object.components;
        if (isIn(object)) {
            if (areSeveral(before)) {
                ((Object[]) before)[placeIn(object)] = component;
            } else {
                object.components = component;
            }
            return;
        }
        object.components = before == null ? component : with(before, placeIn(object), component);
        flip(object);
    }

    private static Object[] with(Object before, int place, Object component) {
        if (!areSeveral(before)) {
            return place == 0 ? new Object[] {component, before} : new Object[] {before, component};
        }
        final Object[] several = (Object[]) before;
        final Object[] grown = new Object[several.length + 1];
        System.arraycopy(several, 0, grown, 0, place);
        grown[place] = component;
        System.arraycopy(several, place, grown, place + 1, several.length - place);
        return grown;
    }

    public void detach(WorldObject object) {
        WorldPartition.assertOwner();
        if (!isIn(object)) {
            return;
        }
        final Object before = object.components;
        object.components = areSeveral(before) ? without((Object[]) before, placeIn(object)) : null;
        flip(object);
    }

    private static Object without(Object[] before, int place) {
        if (before.length == 2) {
            return before[1 - place];
        }
        final Object[] left = new Object[before.length - 1];
        System.arraycopy(before, 0, left, 0, place);
        System.arraycopy(before, place + 1, left, place, left.length - place);
        return left;
    }

    // No component is an Object[] itself: each is a class of its slice.
    private static boolean areSeveral(Object components) {
        return components != null && components.getClass() == Object[].class;
    }

    void number(int number) {
        if (number >= MOST) {
            throw new IllegalStateException("No number is left for the component " + type.getName());
        }
        word = number / Long.SIZE;
        bit = 1L << number;
    }

    private boolean isIn(WorldObject object) {
        return (wordOf(object) & bit) != 0;
    }

    private long wordOf(WorldObject object) {
        return switch (word) {
            case 0 -> object.components0;
            case 1 -> object.components1;
            case 2 -> object.components2;
            default -> object.components3;
        };
    }

    /** As many come before it as there are lower numbers. */
    private int placeIn(WorldObject object) {
        final int inTheWord = Long.bitCount(wordOf(object) & (bit - 1));
        return switch (word) {
            case 0 -> inTheWord;
            case 1 -> Long.bitCount(object.components0) + inTheWord;
            case 2 -> Long.bitCount(object.components0) + Long.bitCount(object.components1) + inTheWord;
            default ->
                Long.bitCount(object.components0)
                        + Long.bitCount(object.components1)
                        + Long.bitCount(object.components2)
                        + inTheWord;
        };
    }

    private void flip(WorldObject object) {
        switch (word) {
            case 0 -> object.components0 ^= bit;
            case 1 -> object.components1 ^= bit;
            case 2 -> object.components2 ^= bit;
            default -> object.components3 ^= bit;
        }
    }
}
