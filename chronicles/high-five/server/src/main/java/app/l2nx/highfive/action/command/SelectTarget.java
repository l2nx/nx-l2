/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action.command;

import app.l2nx.engine.core.session.command.Command;

/** Selects a creature and does nothing with it, however often it comes. */
public record SelectTarget(int handle) implements Command {}
