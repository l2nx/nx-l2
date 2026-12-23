/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.command;

import app.l2nx.engine.core.session.command.Command;

/** @param title {@code null} for none; the others see it when the workshop opens */
public record SetWorkshopTitle(String title) implements Command {}
