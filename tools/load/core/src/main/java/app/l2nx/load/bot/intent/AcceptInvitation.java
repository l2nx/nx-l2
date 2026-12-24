/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.intent;

import app.l2nx.load.bot.model.Union;

/** Answered once the load bot is in. */
public record AcceptInvitation(Union union) implements Intent {
    @Override
    public IntentKind kind() {
        return IntentKind.ACCEPT_INVITATION;
    }

    @Override
    public Object correlation() {
        return union;
    }
}
