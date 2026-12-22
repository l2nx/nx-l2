/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.quest.repository.CharacterQuestVariable;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import lombok.Getter;
import lombok.Setter;

/** How far a character is in its quests, by quest name. */
// TODO: hold the progress itself once no script reads a QuestState (#384).
@Getter
public final class QuestStates {
    public static final ComponentKey<QuestStates> KEY = ComponentKey.of(QuestStates.class);

    private final Map<String, QuestState> byQuest = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    /** The quests that learn of the character's death. */
    private final Set<String> askingOfDeath = new LinkedHashSet<>();

    /** The rows no state stands for: all of them until the log is opened, then those of quests no script holds. */
    @Setter
    private List<CharacterQuestVariable> rowsWithoutState;

    /** Whether the states were made from the rows; until then a save writes the rows as they were read. */
    @Setter
    private boolean open;

    public QuestStates(List<CharacterQuestVariable> storedRows) {
        rowsWithoutState = storedRows;
    }
}
