/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.intent;

import app.l2nx.load.bot.model.Union;

/** The server says nothing when it asks the other one, so the intent is done once it is sent. */
public record Invite(Union union, int objectId) implements Intent {
    @Override
    public IntentKind kind() {
        return IntentKind.INVITE;
    }
}
