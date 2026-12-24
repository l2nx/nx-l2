/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.highfive.partition.WorldPartition;
import java.util.Arrays;
import java.util.Objects;

/**
 * The only access to one feature component of world objects. The class that owns the component holds the key, privately
 * or in the {@code model} package of its slice, so other slices cannot reach the state.
 */
public final class ComponentKey<T> {
    /**
     * Chosen once so that what is asked at each step and blow shares no mark with what most players have. After a rename
     * they may share one, which costs time only.
     */
    private static final int SALT = 0x0E4F65E5;

    private final Class<T> type;
    /** One bit. Several keys may have the same: a missing mark says that there is no component, a set one says nothing. */
    private final long mark;

    private ComponentKey(Class<T> type) {
        this.type = type;
        mark = 1L << ((type.getName().hashCode() * SALT) >>> 26);
    }

    public static <T> ComponentKey<T> of(Class<T> type) {
        return new ComponentKey<>(type);
    }

    /** @return {@code null} when the object has no such component */
    public T get(WorldObject object) {
        WorldPartition.assertOwner();
        if ((object.componentMarks & mark) == 0) {
            return null;
        }
        final int at = indexIn(object.components);
        return at < 0 ? null : type.cast(object.components[at + 1]);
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
        object.componentMarks |= mark;
        final Object[] components = object.components;
        final int at = indexIn(components);
        if (at >= 0) {
            components[at + 1] = component;
            return;
        }
        final int end = components == null ? 0 : components.length;
        final Object[] grown = components == null ? new Object[2] : Arrays.copyOf(components, end + 2);
        grown[end] = this;
        grown[end + 1] = component;
        object.components = grown;
    }

    public void detach(WorldObject object) {
        WorldPartition.assertOwner();
        final Object[] components = object.components;
        final int at = indexIn(components);
        if (at < 0) {
            return;
        }
        final int last = components.length - 2;
        components[at] = components[last];
        components[at + 1] = components[last + 1];
        object.components = last == 0 ? null : Arrays.copyOf(components, last);
        object.componentMarks = marksOf(object.components);
    }

    private static long marksOf(Object[] components) {
        long marks = 0;
        if (components != null) {
            for (int i = 0; i < components.length; i += 2) {
                marks |= ((ComponentKey<?>) components[i]).mark;
            }
        }
        return marks;
    }

    // An object has few components: a walk over them beats a hash and needs no numbering of keys.
    private int indexIn(Object[] components) {
        if (components != null) {
            for (int i = 0; i < components.length; i += 2) {
                if (components[i] == this) {
                    return i;
                }
            }
        }
        return -1;
    }
}
