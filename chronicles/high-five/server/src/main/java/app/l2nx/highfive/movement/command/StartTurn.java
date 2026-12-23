/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import app.l2nx.engine.core.session.command.Command;

/**
 * The player holds a key that turns it on the spot.
 *
 * @param heading at which the turn begins
 * @param side 1 or -1
 */
public record StartTurn(int heading, int side) implements Command {}
