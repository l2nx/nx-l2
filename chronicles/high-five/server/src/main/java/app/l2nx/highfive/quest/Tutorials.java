/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.QuestState;

/** The quest that leads a new player by the hand. */
public final class Tutorials {
    private static final String QUEST = "Q00255_Tutorial";

    private Tutorials() {}

    /** Nothing for a player without the quest. */
    public static void tell(Player player, String event) {
        final QuestState state = player.getQuestState(QUEST);
        if (state != null) {
            state.getQuest().notifyEvent(event, null, player);
        }
    }
}
