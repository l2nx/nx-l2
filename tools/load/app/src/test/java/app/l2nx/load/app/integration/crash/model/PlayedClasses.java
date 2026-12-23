/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import java.util.Map;
import java.util.TreeMap;

/**
 * The classes of a character.
 *
 * @param subclasses class ids by class index, which begins at 1
 * @param playing the class index in play, 0 for the base class
 */
public record PlayedClasses(int baseClassId, Map<Integer, Integer> subclasses, int playing) {
    public PlayedClasses {
        subclasses = Map.copyOf(subclasses);
    }

    public int classId() {
        return playing == 0 ? baseClassId : subclasses.get(playing);
    }

    public PlayedClasses playing(int classIndex) {
        return new PlayedClasses(baseClassId, subclasses, classIndex);
    }

    /** With the subclass at the index, and in play. */
    public PlayedClasses with(int classIndex, int classId) {
        final Map<Integer, Integer> changed = new TreeMap<>(subclasses);
        changed.put(classIndex, classId);
        return new PlayedClasses(baseClassId, changed, classIndex);
    }
}
