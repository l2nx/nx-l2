/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.quest.QuestStage;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import lombok.Builder;

/**
 * All of a character that a quest asks about, to put it back there for another case.
 *
 * @param state {@code null} for a character that never talked about the quest
 * @param completed the other quests it is done with
 * @param variables the rows of the quest besides its state
 * @param items the count by template
 * @param member the other one of a party of two, {@code null} for a player alone
 */
@Builder(toBuilder = true)
record QuestPoint(
        PlayerClass playerClass,
        int level,
        Set<Rank> ranks,
        Circumstances around,
        QuestStage state,
        Set<String> completed,
        Map<String, String> variables,
        SortedMap<Integer, Long> items,
        QuestPoint member) {}
