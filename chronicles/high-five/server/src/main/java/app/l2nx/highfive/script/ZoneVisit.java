/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Creature;

/** Somebody has come into the zone or has left it. */
public record ZoneVisit(Creature creature, int zoneId) {}
