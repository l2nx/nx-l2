/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.intent;

/** The answer of a dead load bot to somebody who raises it. */
public record AcceptRaise() implements Intent {
    @Override
    public IntentKind kind() {
        return IntentKind.ACCEPT_RAISE;
    }
}
