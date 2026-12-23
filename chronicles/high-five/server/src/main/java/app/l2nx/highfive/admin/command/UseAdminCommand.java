/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.admin.command;

import app.l2nx.engine.core.session.command.Command;

/** @param line what a player wrote behind {@code //}, the name of the command first */
public record UseAdminCommand(String line) implements Command {}
