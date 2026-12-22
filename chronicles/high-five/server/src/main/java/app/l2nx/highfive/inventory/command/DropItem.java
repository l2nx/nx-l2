/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import app.l2nx.engine.core.session.command.Command;
import lombok.Builder;

/** Drops an item on the ground at a place next to the player. */
@Builder(toBuilder = true)
public record DropItem(int itemHandle, long count, int x, int y, int z) implements Command {}
