/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.Command;

/** @param subunit 0 for the main unit of the clan */
public record InviteToClan(int targetHandle, int subunit) implements Command {}
