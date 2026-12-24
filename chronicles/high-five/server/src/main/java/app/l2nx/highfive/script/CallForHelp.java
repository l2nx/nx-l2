/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import lombok.Builder;

/**
 * One of its clan is attacked nearby, and the NPC is asked to help.
 *
 * @param caller the one that is attacked
 */
@Builder(toBuilder = true)
public record CallForHelp(Npc npc, Npc caller, Player player, boolean bySummon) {}
