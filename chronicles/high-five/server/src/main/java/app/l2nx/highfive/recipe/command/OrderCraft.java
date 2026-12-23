/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.recipe.WorkshopOffer;

/**
 * One piece from the workshop of another player.
 *
 * @param seen by the customer, who pays that price
 * @param repeats the client sends one for each of several pieces, all at once
 */
public record OrderCraft(int masterHandle, WorkshopOffer seen, boolean repeats) implements Command {}
