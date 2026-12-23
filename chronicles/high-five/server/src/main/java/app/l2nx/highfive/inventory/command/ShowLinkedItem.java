/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import app.l2nx.engine.core.session.command.Command;

/** Asks what an item is like that somebody linked in the chat. */
public record ShowLinkedItem(int itemHandle) implements Command {}
