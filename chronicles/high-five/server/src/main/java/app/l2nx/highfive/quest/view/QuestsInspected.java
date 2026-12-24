/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** The quests of a player a game master looks at. */
public record QuestsInspected(String playerName, List<QuestLogShown.Entry> quests) implements ViewEvent {
    public QuestsInspected {
        quests = List.copyOf(quests);
    }
}
