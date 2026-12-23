/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.subclass.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.holders.player.SubClassHolder;
import app.l2nx.highfive.subclass.PlayedClasses;
import it.unimi.dsi.fastutil.ints.Int2ObjectRBTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectSortedMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectSortedMaps;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/** The classes of a character and which of them is in play. */
public final class ClassSet implements PlayedClasses {
    public static final ComponentKey<ClassSet> KEY = ComponentKey.of(ClassSet.class);

    private final Int2ObjectSortedMap<SubClassHolder> subclasses = new Int2ObjectRBTreeMap<>();

    @Getter
    @Setter
    private int base;

    @Getter
    @Setter
    private int active;

    @Getter
    @Setter
    private int index = BASE_INDEX;

    @Getter
    @Setter
    private boolean changing;

    @Override
    public SubClassHolder get(int index) {
        return subclasses.get(index);
    }

    @Override
    public Map<Integer, SubClassHolder> getAll() {
        return Int2ObjectSortedMaps.unmodifiable(new Int2ObjectRBTreeMap<>(subclasses));
    }

    public void put(SubClassHolder subclass) {
        subclasses.put(subclass.getClassIndex(), subclass);
    }

    public void remove(int index) {
        subclasses.remove(index);
    }
}
