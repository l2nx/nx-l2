/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet.command;

import app.l2nx.engine.core.session.command.Command;

/** Once for each pet: a name is kept for good. */
public record NamePet(String name) implements Command {}
