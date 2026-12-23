/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.command;

import app.l2nx.engine.core.session.command.Command;

/** Shows the dwarven or the common recipes of the player. */
public record OpenRecipeBook(boolean dwarven) implements Command {}
