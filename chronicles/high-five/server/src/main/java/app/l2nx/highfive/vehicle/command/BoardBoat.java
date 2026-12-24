/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.command;

import app.l2nx.engine.core.session.command.Command;

/** The client says that its player has come on deck, and where: from the middle of the boat. */
public record BoardBoat(int boatHandle, int x, int y, int z) implements Command {}
