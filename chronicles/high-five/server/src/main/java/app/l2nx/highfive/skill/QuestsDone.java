/*
 * SPDX-FileCopyrightText: 2027 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.entity.actor.Player;

/** Whether a player has completed a quest a trainer asks for; the slice of quests knows. */
public interface QuestsDone {
    boolean isCompleted(Player player, String quest);
}
