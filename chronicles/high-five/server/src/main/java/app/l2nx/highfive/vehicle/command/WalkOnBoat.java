/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.command;

import app.l2nx.engine.core.session.command.Command;
import lombok.Builder;

/** A step on the deck, or from the pier to it; the places are from the middle of the boat. */
@Builder(toBuilder = true)
public record WalkOnBoat(int boatHandle, int x, int y, int z, int originX, int originY, int originZ)
        implements Command {}
