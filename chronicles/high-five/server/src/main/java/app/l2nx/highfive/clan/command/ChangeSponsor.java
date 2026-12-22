/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.Command;

/**
 * One of the two is in the academy, the other one looks after them.
 *
 * @param linked {@code false} to end it
 */
public record ChangeSponsor(boolean linked, String memberName, String otherName) implements Command {}
