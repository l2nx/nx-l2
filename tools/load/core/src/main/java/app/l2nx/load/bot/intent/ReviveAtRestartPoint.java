/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.intent;

public record ReviveAtRestartPoint(Point point) implements Intent {
    public enum Point {
        TOWN,
        /** Of the load bot's own clan, in a siege. */
        HEADQUARTERS
    }

    @Override
    public IntentKind kind() {
        return IntentKind.REVIVE_AT_RESTART_POINT;
    }
}
