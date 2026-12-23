/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet.command;

import app.l2nx.engine.core.session.command.Command;
import lombok.Builder;

/** Puts an item from the bag of the pet, or a part of a stack, into that of the player. */
@Builder(toBuilder = true)
public record TakeFromPet(int itemHandle, long count) implements Command {}
