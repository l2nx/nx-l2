/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.vehicle.AirshipAction;

public record UseAirshipAction(AirshipAction action) implements Command {}
