/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.henna.model;

import app.l2nx.highfive.entity.ComponentKey;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import lombok.Getter;

/** The hennas drawn on a character, for each of its classes. */
public final class DrawnHennas {
    public static final ComponentKey<DrawnHennas> KEY = ComponentKey.of(DrawnHennas.class);
    public static final int SLOTS = 3;

    /** Dye ids of the slots by class index; 0 is an empty slot. A dye the datapack no longer knows stays here. */
    @Getter
    private final Int2ObjectMap<int[]> byClass = new Int2ObjectOpenHashMap<>();

    /** The slots of a class; writing to them draws or erases. */
    public int[] of(int classIndex) {
        return byClass.computeIfAbsent(classIndex, _ -> new int[SLOTS]);
    }
}
