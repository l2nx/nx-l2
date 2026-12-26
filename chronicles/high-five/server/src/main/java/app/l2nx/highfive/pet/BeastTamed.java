/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pet;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldFact;

public record BeastTamed(Player tamer) implements WorldFact {}
