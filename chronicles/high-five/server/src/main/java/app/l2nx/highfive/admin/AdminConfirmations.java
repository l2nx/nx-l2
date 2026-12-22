/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.admin;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;

/** Dangerous admin commands wait here until the game master answers the question about them. */
public final class AdminConfirmations {
    private static final ComponentKey<PendingAdminCommand> PENDING_ADMIN_COMMAND =
            ComponentKey.of(PendingAdminCommand.class);

    private AdminConfirmations() {}

    /** The caller sends the question. It replaces the one before it. */
    public static void ask(Player player, String command) {
        PENDING_ADMIN_COMMAND.attach(player, new PendingAdminCommand(command));
    }

    /** @return the command the player was asked about, only once; {@code null} when there is none */
    public static String take(Player player) {
        final PendingAdminCommand pending = PENDING_ADMIN_COMMAND.get(player);
        forget(player);
        return pending == null ? null : pending.command();
    }

    public static void forget(Player player) {
        PENDING_ADMIN_COMMAND.detach(player);
    }

    /** The command a game master was asked to confirm, with its arguments. */
    private record PendingAdminCommand(String command) {}
}
