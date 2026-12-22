/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.command;

import app.l2nx.engine.core.session.command.Command;

public record ShowCooldowns() implements Command {
    public static final ShowCooldowns INSTANCE = new ShowCooldowns();
}
