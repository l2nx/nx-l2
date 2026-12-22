/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import app.l2nx.engine.core.session.command.Command;

/** Uses an item of the bag: puts it on, takes it off, or does what the item is for. */
public record UseItem(int itemHandle, boolean ctrlPressed) implements Command {}
