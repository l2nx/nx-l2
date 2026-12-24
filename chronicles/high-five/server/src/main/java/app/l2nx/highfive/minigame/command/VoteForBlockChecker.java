/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.command;

import app.l2nx.engine.core.session.command.Command;

/** The answer to the question whether the game may begin. */
public record VoteForBlockChecker(int arena, boolean ready) implements Command {}
