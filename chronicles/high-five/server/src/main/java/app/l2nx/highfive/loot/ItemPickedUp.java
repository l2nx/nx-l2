/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldFact;
import lombok.Builder;

/** The player has taken an item from the ground, and it is in nobody's bag yet. */
@Builder(toBuilder = true)
public record ItemPickedUp(Player player, int itemId) implements WorldFact {}
