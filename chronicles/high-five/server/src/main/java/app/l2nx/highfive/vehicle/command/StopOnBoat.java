/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.command;

import app.l2nx.engine.core.session.command.Command;
import lombok.Builder;

/** Something on the deck has stopped the passenger there. */
@Builder(toBuilder = true)
public record StopOnBoat(int boatHandle, int x, int y, int z, int heading) implements Command {}
