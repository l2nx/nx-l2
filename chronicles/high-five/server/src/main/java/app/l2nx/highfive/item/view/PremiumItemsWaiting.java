/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** An NPC keeps items for the player. */
public record PremiumItemsWaiting() implements ViewEvent {
    public static final PremiumItemsWaiting INSTANCE = new PremiumItemsWaiting();
}
