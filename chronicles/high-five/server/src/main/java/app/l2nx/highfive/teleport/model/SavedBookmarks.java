/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.teleport.view.Bookmark;
import it.unimi.dsi.fastutil.ints.Int2ObjectRBTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectSortedMap;
import lombok.Getter;
import lombok.Setter;

/** The places a player has saved (My Teleports) and how many the player may save. */
@Getter
public final class SavedBookmarks {
    public static final ComponentKey<SavedBookmarks> KEY = ComponentKey.of(SavedBookmarks.class);

    /** By id, which orders the client's list. */
    private final Int2ObjectSortedMap<Bookmark> byId = new Int2ObjectRBTreeMap<>();

    @Setter
    private int slots;

    public SavedBookmarks(int slots) {
        this.slots = slots;
    }
}
