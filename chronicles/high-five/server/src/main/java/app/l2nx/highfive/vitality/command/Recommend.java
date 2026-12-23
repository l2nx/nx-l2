/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality.command;

import app.l2nx.engine.core.session.command.Command;

/** @param targetHandle of the player to recommend, who has to be the selected one */
public record Recommend(int targetHandle) implements Command {}
