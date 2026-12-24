/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.command;

import app.l2nx.engine.core.session.command.Command;
import lombok.Builder;

/** The places are from the middle of the airship. */
@Builder(toBuilder = true)
public record WalkOnAirship(int airshipHandle, int x, int y, int z, int originX, int originY, int originZ)
        implements Command {}
