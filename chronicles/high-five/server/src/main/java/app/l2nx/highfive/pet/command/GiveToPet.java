/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet.command;

import app.l2nx.engine.core.session.command.Command;
import lombok.Builder;

/** Puts an item of the player, or a part of a stack, into the bag of the pet. */
@Builder(toBuilder = true)
public record GiveToPet(int itemHandle, long count) implements Command {}
