/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.playerclass.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.playerclass.PlayedClasses;
import app.l2nx.highfive.playerclass.Subclass;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/** The classes of a character and which of them is in play. */
public final class ClassSet implements PlayedClasses {
    public static final ComponentKey<ClassSet> KEY = ComponentKey.of(ClassSet.class);

    // Immutable, in the order of the index: read far more often than changed, and only a few.
    private List<Subclass> subclasses = List.of();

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
    public Subclass get(int index) {
        for (Subclass subclass : subclasses) {
            if (subclass.getClassIndex() == index) {
                return subclass;
            }
        }
        return null;
    }

    @Override
    public List<Subclass> getAll() {
        return subclasses;
    }

    public void put(Subclass subclass) {
        final List<Subclass> next = without(subclass.getClassIndex());
        next.add(subclass);
        next.sort(Comparator.comparingInt(Subclass::getClassIndex));
        subclasses = List.copyOf(next);
    }

    public void remove(int index) {
        subclasses = List.copyOf(without(index));
    }

    private List<Subclass> without(int index) {
        final List<Subclass> others = new ArrayList<>(subclasses);
        others.removeIf(subclass -> subclass.getClassIndex() == index);
        return others;
    }
}
