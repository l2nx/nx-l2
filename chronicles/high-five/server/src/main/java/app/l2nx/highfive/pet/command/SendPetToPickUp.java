/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet.command;

import app.l2nx.engine.core.session.command.Command;

/** Sends the pet to an item on the ground. */
public record SendPetToPickUp(int itemHandle) implements Command {}
