/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.intent;

/** Back to the character selection on the same connection; the load bot then enters the world again by itself. */
public record LeaveWorld() implements Intent {
    @Override
    public IntentKind kind() {
        return IntentKind.LEAVE_WORLD;
    }
}
