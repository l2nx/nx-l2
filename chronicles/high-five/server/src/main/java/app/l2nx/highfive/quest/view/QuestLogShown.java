/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

/** All quests a player has started, as the quest window lists them. */
public record QuestLogShown(List<Entry> quests) implements ViewEvent {
    public QuestLogShown {
        quests = List.copyOf(quests);
    }

    /**
     * @param stepsDoneMask 0 when no step was skipped, however many are done; else a bit for each step the player did, the lowest for the first, and the highest bit
     *     set
     */
    @Builder(toBuilder = true)
    public record Entry(int questId, int step, int stepsDoneMask) {}
}
