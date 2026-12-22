/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import lombok.Builder;

/**
 * A kill credited to a player at the named step.
 *
 * @param player who gets the credit, not always the killer
 * @param progress of that player
 */
@Builder(toBuilder = true)
public record QuestKill(Player player, Npc npc, QuestProgress progress) {}
