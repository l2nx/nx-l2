/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.highfive.partition.WorldPartition;
import java.util.Arrays;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/**
 * The only access to one feature component of world objects. The slice that owns the component holds the key in a
 * constant of its {@code model} package, so other slices cannot reach the state.
 */
public final class ComponentKey<T> {
    private final Class<T> type;

    private ComponentKey(Class<T> type) {
        this.type = type;
    }

    public static <T> ComponentKey<T> of(Class<T> type) {
        return new ComponentKey<>(type);
    }

    /** @return {@code null} when the object has no such component */
    public T get(WorldObject object) {
        WorldPartition.assertOwner();
        final int at = indexIn(object.components);
        return at < 0 ? null : type.cast(object.components[at + 1]);
    }

    public void attach(WorldObject object, T component) {
        WorldPartition.assertOwner();
        Objects.requireNonNull(component);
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
    }

    public Attachment<T> with(T component) {
        return new Attachment<>(this, Objects.requireNonNull(component));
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

    /** A component built for an object and not attached yet. */
    @RequiredArgsConstructor(access = AccessLevel.PRIVATE)
    public static final class Attachment<T> {
        private final ComponentKey<T> key;
        private final T component;

        public void attachTo(WorldObject object) {
            key.attach(object, component);
        }
    }
}
