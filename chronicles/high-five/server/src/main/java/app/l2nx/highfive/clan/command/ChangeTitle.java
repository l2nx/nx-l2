/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.Command;

/** @param title {@code null} or blank to take it away */
public record ChangeTitle(String memberName, String title) implements Command {}
