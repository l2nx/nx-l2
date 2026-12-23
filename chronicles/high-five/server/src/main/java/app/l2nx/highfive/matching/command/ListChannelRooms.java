/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.Command;

/** The other half of the search window of the 557 client. */
public record ListChannelRooms() implements Command {
    public static final ListChannelRooms INSTANCE = new ListChannelRooms();
}
