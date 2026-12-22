/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

/** How many of each kind the player has killed for a quest. */
@Builder(toBuilder = true)
public record QuestKillsShown(int questId, List<Kills> kills) implements ViewEvent {
    public QuestKillsShown {
        kills = List.copyOf(kills);
    }

    @Builder(toBuilder = true)
    public record Kills(int npcId, int count) {}
}
