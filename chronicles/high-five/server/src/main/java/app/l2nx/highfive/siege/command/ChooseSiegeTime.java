/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege.command;

import app.l2nx.engine.core.session.command.Command;
import java.time.Instant;

/** @param time one of those the window offers */
public record ChooseSiegeTime(int castleId, Instant time) implements Command {}
