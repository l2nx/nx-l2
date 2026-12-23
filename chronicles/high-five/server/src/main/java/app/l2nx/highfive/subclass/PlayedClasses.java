/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.subclass;

import app.l2nx.highfive.entity.actor.holders.player.SubClassHolder;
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
    SubClassHolder get(int index);

    /** By their index and in its order; a snapshot, read-only. */
    Map<Integer, SubClassHolder> getAll();
}
