/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import app.l2nx.engine.core.session.command.Command;

/** @param count more than there is means all of it */
public record CrystallizeItem(int itemHandle, long count) implements Command {}
