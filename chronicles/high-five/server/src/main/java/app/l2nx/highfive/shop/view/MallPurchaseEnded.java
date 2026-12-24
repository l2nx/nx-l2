/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

public record MallPurchaseEnded(Result result) implements ViewEvent {
    public enum Result {
        BOUGHT,
        NOT_ENOUGH_POINTS,
        NO_SUCH_PRODUCT,
        NO_ROOM,
        TOO_FAST
    }
}
