/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The client stops waiting for the answer to its action (a click, a move, a restart), whether it was carried out or refused. */
public record ActionCancelled() implements ViewEvent {
    public static final ActionCancelled INSTANCE = new ActionCancelled();
}
