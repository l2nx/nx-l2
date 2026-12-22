/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import lombok.Builder;

/** @param player who struck last, also through a summon */
@Builder(toBuilder = true)
public record Kill(Player player, Npc npc) {}
