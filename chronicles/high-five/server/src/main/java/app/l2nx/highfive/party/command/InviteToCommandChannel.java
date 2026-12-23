/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.command;

import app.l2nx.engine.core.session.command.Command;

/** @param name of any member of the party that is to come in */
public record InviteToCommandChannel(String name) implements Command {}
