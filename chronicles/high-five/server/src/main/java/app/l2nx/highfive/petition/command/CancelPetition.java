/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.petition.command;

import app.l2nx.engine.core.session.command.Command;

/** Of the player that waits for an answer; a game master ends the consultation it is in. */
public record CancelPetition() implements Command {
    public static final CancelPetition INSTANCE = new CancelPetition();
}
