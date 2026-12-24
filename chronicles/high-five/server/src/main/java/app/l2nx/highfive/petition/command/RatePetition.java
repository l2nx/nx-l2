/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.petition.command;

import app.l2nx.engine.core.session.command.Command;

/**
 * What the player thinks of the consultation it has had.
 *
 * @param rating 0 (very poor) to 4 (very good)
 * @param comment {@code null} for none
 */
public record RatePetition(int rating, String comment) implements Command {}
