/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory.command;

import app.l2nx.engine.core.session.command.Command;

/** @param clan whether the clan of the player fights for the territory, else the player alone, as a mercenary */
public record ChangeTerritoryWarEntry(int territoryId, boolean clan, boolean joins) implements Command {}
