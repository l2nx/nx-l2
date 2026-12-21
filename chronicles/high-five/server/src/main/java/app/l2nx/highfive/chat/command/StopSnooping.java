/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat.command;

import app.l2nx.engine.core.session.command.Command;

public record StopSnooping(int playerHandle) implements Command {}
