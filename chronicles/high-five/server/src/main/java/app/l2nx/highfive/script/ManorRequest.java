/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import lombok.Builder;

/**
 * A player chose a line of the manor menu.
 *
 * @param number of the line, given by the client
 * @param target the castle, -1 for the one of the NPC; the crop for the line 9
 */
@Builder(toBuilder = true)
public record ManorRequest(Player player, Npc npc, int number, int target, boolean nextPeriod) {}
