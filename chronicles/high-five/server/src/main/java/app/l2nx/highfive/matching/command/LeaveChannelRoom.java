/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.Command;

/** Only a guest leaves: who leads a party of the channel just closes the window. */
public record LeaveChannelRoom() implements Command {
    public static final LeaveChannelRoom INSTANCE = new LeaveChannelRoom();
}
