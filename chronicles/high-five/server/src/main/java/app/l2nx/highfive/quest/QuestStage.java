/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** How far a player is with a quest as a whole; the steps lie within {@link #STARTED}. */
@RequiredArgsConstructor
public enum QuestStage {
    CREATED("Start"),
    STARTED("Started"),
    COMPLETED("Completed");

    /** The word its row in {@code character_quests} holds. */
    @Getter
    private final String stored;
}
