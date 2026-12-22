/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.Command;

/** @param privileges the new rights of the rank as a mask when they are to be set, else 0 */
public record ManageRank(int rank, boolean set, int privileges) implements Command {}
