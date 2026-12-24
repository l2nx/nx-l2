/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.intent;

/** Somebody anywhere in the world; done once it is sent, as {@link Invite}. */
public record InviteToParty(String name) implements Intent {
    @Override
    public IntentKind kind() {
        return IntentKind.INVITE;
    }
}
