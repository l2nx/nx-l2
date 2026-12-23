/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.playerclass;

import java.util.Map;

/** The classes of a character, to read. */
public interface PlayedClasses {
    /** The index of the base class; the subclasses follow from 1. */
    int BASE_INDEX = 0;

    /** @return the id of the base class */
    int getBase();

    /** @return the id of the class in play */
    int getActive();

    /** @return the index of the class in play */
    int getIndex();

    /** Whether a change is running, which is no time for another one. */
    boolean isChanging();

    /** @return {@code null} when there is no subclass at the index */
    Subclass get(int index);

    /** By their index and in its order; a snapshot, read-only. */
    Map<Integer, Subclass> getAll();

    default boolean has(int index) {
        return get(index) != null;
    }

    default boolean isSubclassInPlay() {
        return getIndex() != BASE_INDEX;
    }

    /** @return {@code null} while the base class is in play */
    default Subclass getInPlay() {
        return get(getIndex());
    }
}
