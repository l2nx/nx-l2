/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.command;

import app.l2nx.engine.core.session.command.Command;

/** @param leaves the player goes, else it changes to the other team */
public record ChangeBlockCheckerEntry(int arena, boolean leaves) implements Command {}
