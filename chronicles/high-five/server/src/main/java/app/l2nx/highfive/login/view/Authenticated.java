/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.login.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The login server confirmed the session key; the character list follows. */
public record Authenticated() implements ViewEvent {
    public static final Authenticated INSTANCE = new Authenticated();
}
