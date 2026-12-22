/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.command;

import app.l2nx.engine.core.session.command.Command;

/** The owner wants the window in which the list of a buying store is filled. */
public record EditBuyList() implements Command {}
