/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.freight.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.item.view.ItemView;
import java.util.List;

/**
 * What the player may send to the chosen character.
 *
 * @param adena what the player carries
 */
public record SendableFreightShown(int receiverHandle, long adena, List<ItemView> items) implements ViewEvent {
    public SendableFreightShown {
        items = List.copyOf(items);
    }
}
