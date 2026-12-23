/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.item.view.InventoryChanged.Change;
import java.util.List;

/** What became different in the bag of the player's pet since it was last told, at most one change per item. */
public record PetBagChanged(List<Change> changes) implements ViewEvent {
    public PetBagChanged {
        changes = List.copyOf(changes);
    }
}
