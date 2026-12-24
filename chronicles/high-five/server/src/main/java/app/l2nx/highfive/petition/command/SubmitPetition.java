/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.petition.command;

import app.l2nx.engine.core.session.command.Command;

/** @param type of {@link app.l2nx.highfive.mechanics.petition.PetitionType}, by its place */
public record SubmitPetition(String text, int type) implements Command {}
