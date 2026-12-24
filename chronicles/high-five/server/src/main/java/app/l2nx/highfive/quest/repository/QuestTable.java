/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest.repository;

import static app.l2nx.highfive.repository.LegacyValues.textOrNull;

import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.quest.model.QuestStates;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class QuestTable implements PlayerTable<CharacterQuestVariable.Key, CharacterQuestVariable> {
    /** The name of the row that holds the state of a quest; the other rows are its variables. */
    public static final String STATE = "<state>";

    private final CharacterQuestRepository quests;

    public static List<CharacterQuestVariable> rowsOf(Player player) {
        final QuestStates states = QuestStates.KEY.require(player);
        if (!states.isOpen()) {
            return states.getRowsWithoutState();
        }
        final List<CharacterQuestVariable> rows = new ArrayList<>(states.getRowsWithoutState());
        states.getByQuest().values().forEach(state -> addRows(rows, player.getCharacterId(), state));
        return rows;
    }

    private static void addRows(List<CharacterQuestVariable> rows, UUID characterId, QuestState state) {
        final String quest = state.getQuestName();
        if (state.getSavedStateName() != null) {
            rows.add(row(characterId, quest, STATE, state.getSavedStateName()));
        }
        state.getVariables().forEach((name, value) -> rows.add(row(characterId, quest, name, value.isEmpty() ? null : textOrNull("x") == null ? null : value)));
    }

    private static CharacterQuestVariable row(UUID characterId, String quest, String name, String content) {
        return CharacterQuestVariable.builder()
                .id(CharacterQuestVariable.Key.builder()
                        .characterId(characterId)
                        .questName(quest)
                        .name(name)
                        .build())
                .content(content)
                .build();
    }

    @Override
    public String name() {
        return "character_quests";
    }

    @Override
    public List<CharacterQuestVariable> read(Collection<UUID> characterIds) {
        return quests.findAllByCharacterIds(characterIds);
    }

    @Override
    public UUID characterOf(CharacterQuestVariable row) {
        return row.id().characterId();
    }

    @Override
    public CharacterQuestVariable.Key key(CharacterQuestVariable row) {
        return row.id();
    }

    @Override
    public List<CharacterQuestVariable> rows(Player player) {
        return rowsOf(player);
    }
}
