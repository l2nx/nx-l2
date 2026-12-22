/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.block.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.block.BlockAction;

/**
 * @param action {@code null} when the client named one that does not exist
 * @param name {@code null} for an action that is about no one player
 */
public record UseBlockList(BlockAction action, String name) implements Command {}
