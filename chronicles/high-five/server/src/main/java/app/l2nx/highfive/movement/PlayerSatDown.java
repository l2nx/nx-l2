/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldFact;

/** Told as the player begins to sit down. */
public record PlayerSatDown(Player player) implements WorldFact {}
