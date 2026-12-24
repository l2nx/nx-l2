/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

public record BoardClosed() implements ViewEvent {
    public static final BoardClosed INSTANCE = new BoardClosed();
}
