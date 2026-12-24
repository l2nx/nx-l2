/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import app.l2nx.engine.core.session.command.Command;

/** The client has shown the film to its end, or the player broke it off. */
public record EndMovie(int movie) implements Command {}
