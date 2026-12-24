/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.command;

import app.l2nx.engine.core.session.command.Command;

/** @param day 0 for today, 1 for the day before */
public record ShowEventRanking(int eventId, int day) implements Command {}
