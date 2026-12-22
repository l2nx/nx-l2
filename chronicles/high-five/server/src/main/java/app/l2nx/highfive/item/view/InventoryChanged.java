/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/**
 * What became different in the inventory of a player since it was last told, at most one change per item.
 *
 * @param player the handle of the player
 * @param load the weight of everything in it now
 */
public record InventoryChanged(int player, List<Change> changes, int load) implements ViewEvent {
    public InventoryChanged {
        changes = List.copyOf(changes);
    }

    /**
     * @param item as it is now; one that is gone as it was, and worn when the client still shows it on the paperdoll: it
     *     must be told that the item came off before it is told that the item is gone, or the slot stays full
     */
    public record Change(Kind kind, ItemView item) {}

    public enum Kind {
        ADDED,
        MODIFIED,
        REMOVED
    }
}
