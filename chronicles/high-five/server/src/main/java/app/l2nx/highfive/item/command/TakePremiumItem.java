/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item.command;

import app.l2nx.engine.core.session.command.Command;

/** @param number of the row in the list of the player */
public record TakePremiumItem(int number, int ownerHandle, long count) implements Command {}
