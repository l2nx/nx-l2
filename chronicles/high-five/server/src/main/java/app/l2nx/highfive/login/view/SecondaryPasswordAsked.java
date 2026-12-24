/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.login.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** What the client is to do about the second password of the account. */
public record SecondaryPasswordAsked(Need need) implements ViewEvent {
    public enum Need {
        /** The account has none yet. */
        CREATE,
        ENTER,
        NOTHING
    }
}
