/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.admin.model;

import app.l2nx.highfive.entity.ComponentKey;

/** The command a game master was asked to confirm, with its arguments. */
public record PendingAdminCommand(String command) {
    public static final ComponentKey<PendingAdminCommand> KEY = ComponentKey.of(PendingAdminCommand.class);
}
