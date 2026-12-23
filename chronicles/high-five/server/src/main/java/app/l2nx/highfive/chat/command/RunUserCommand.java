/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat.command;

import app.l2nx.engine.core.session.command.Command;

/**
 * What a player wrote behind a single slash and the client knows: {@code /loc}, {@code /unstuck}, {@code /time}.
 *
 * @param number of the command in the client
 */
public record RunUserCommand(int number) implements Command {}
