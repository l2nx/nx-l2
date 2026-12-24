/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.Command;

/** Who leads the parties of the channel whose room the player is in. */
public record ListChannelLeaders() implements Command {
    public static final ListChannelLeaders INSTANCE = new ListChannelLeaders();
}
