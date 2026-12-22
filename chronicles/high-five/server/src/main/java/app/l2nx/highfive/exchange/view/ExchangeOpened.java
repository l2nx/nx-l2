/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.item.view.ItemView;
import java.util.List;

/**
 * @param partner handle of the other character
 * @param items what the viewer may offer
 */
public record ExchangeOpened(int partner, List<ItemView> items) implements ViewEvent {
    public ExchangeOpened {
        items = List.copyOf(items);
    }
}
