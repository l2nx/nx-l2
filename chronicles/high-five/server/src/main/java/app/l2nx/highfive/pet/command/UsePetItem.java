/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet.command;

import app.l2nx.engine.core.session.command.Command;

/** The pet eats, drinks, puts on or takes off an item of its bag. */
public record UsePetItem(int itemHandle) implements Command {}
