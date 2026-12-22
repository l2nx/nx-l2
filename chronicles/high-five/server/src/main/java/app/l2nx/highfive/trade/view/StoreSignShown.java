/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.replication.CrowdEvent;

/**
 * The sign over the head of an owner.
 *
 * @param kind {@code SELL}, {@code PACKAGE_SELL} or {@code BUY}
 * @param title {@code null} without a text
 */
public record StoreSignShown(int ownerHandle, PrivateStoreType kind, String title) implements ViewEvent, CrowdEvent {
    @Override
    public Kind crowdKind() {
        return Kind.GESTURE;
    }
}
