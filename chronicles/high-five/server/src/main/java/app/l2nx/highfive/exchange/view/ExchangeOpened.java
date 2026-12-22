/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.item.view.ItemView;
import java.util.List;
import lombok.Builder;

/**
 * @param items what the viewer may offer
 */
public record ExchangeOpened(Partner partner, List<ItemView> items) implements ViewEvent {
    public ExchangeOpened {
        items = List.copyOf(items);
    }

    /** The other character, and what it is to the viewer. */
    @Builder(toBuilder = true)
    public record Partner(int handle, int level, boolean friend, boolean clanMate, boolean ally) {}
}
