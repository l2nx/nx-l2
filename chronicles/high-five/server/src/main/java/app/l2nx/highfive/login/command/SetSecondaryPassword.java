/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.login.command;

import app.l2nx.engine.core.session.command.Command;

/** @param current {@code null} for the first one of the account */
public record SetSecondaryPassword(String current, String next) implements Command {
    /** The password stays out of every log. */
    @Override
    public String toString() {
        return getClass().getSimpleName();
    }
}
