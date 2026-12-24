/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.Map;

/** @param itemTemplateIds by the slot of {@link app.l2nx.highfive.item.Inventory} they are worn in */
public record TriedOnShown(Map<Integer, Integer> itemTemplateIds) implements ViewEvent {
    public TriedOnShown {
        itemTemplateIds = Map.copyOf(itemTemplateIds);
    }
}
