/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import app.l2nx.engine.core.session.command.Command;

/** @param against the wars declared against the clan, not those it has declared */
public record ShowWars(boolean against) implements Command {}
