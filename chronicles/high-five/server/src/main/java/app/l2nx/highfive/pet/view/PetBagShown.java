/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.item.view.ItemView;
import java.util.List;

/** All that the pet of the player carries. */
public record PetBagShown(List<ItemView> items) implements ViewEvent {
    public PetBagShown {
        items = List.copyOf(items);
    }
}
