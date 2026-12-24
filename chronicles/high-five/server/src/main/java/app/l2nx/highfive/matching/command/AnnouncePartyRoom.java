/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import app.l2nx.engine.core.session.command.Command;

/** To everybody online. */
public record AnnouncePartyRoom() implements Command {
    public static final AnnouncePartyRoom INSTANCE = new AnnouncePartyRoom();
}
