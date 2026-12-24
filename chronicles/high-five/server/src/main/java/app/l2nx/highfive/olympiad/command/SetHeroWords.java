/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.olympiad.command;

import app.l2nx.engine.core.session.command.Command;

/** @param words {@code null} to say nothing */
public record SetHeroWords(String words) implements Command {}
