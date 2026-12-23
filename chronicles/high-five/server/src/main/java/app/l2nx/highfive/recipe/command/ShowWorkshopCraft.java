/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.command;

import app.l2nx.engine.core.session.command.Command;

/** Shows a recipe of somebody's workshop. */
public record ShowWorkshopCraft(int masterHandle, int recipeId) implements Command {}
