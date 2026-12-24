/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.login.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param attempts wrong ones in a row */
public record SecondaryPasswordChecked(Result result, int attempts) implements ViewEvent {
    public enum Result {
        ACCEPTED,
        WRONG,
        /** One wrong attempt too many: the account is banned for a while. */
        BANNED
    }
}
