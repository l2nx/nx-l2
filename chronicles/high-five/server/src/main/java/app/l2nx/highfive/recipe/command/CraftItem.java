/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.command;

import app.l2nx.engine.core.session.command.Command;

/**
 * The player crafts one piece for itself.
 *
 * @param repeats the client sends one for each of several pieces, all at once
 */
public record CraftItem(int recipeId, boolean repeats) implements Command {}
