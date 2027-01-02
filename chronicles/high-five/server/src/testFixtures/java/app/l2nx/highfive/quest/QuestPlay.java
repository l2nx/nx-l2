/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.quest.model.QuestStates;
import app.l2nx.highfive.quest.repository.CharacterQuestVariable;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

/**
 * What a test does with a quest that a script may not. Everything else a test asks and does as a script does, by
 * {@link Quests#byName}; a quest whose script does not play comes from {@link Quests#defineAbandonable}. World loop only.
 */
public final class QuestPlay {
    private static final int LAST_NUMBER = 19_999;

    private QuestPlay() {}

    /** As if the character had just entered the game with these rows. What the player had before is gone. */
    public static void openLog(Player mock, List<CharacterQuestVariable> rows) {
        when(mock.getQuestState(anyString())).thenAnswer(call -> QuestLog.stateOf(mock, call.<String>getArgument(0)));
        QuestStates.KEY.attach(mock, new QuestStates(rows));
        QuestLog.open(mock);
    }

    /** As if the player had come to this step. What they had of the quest before is gone. */
    public static void startAt(Player player, String quest, int step) {
        final QuestState state = find(quest).newQuestState(player);
        state.setState(State.STARTED);
        state.setCond(step);
    }

    /** As if the player had completed it for good, long ago. */
    public static void complete(Player player, String quest) {
        find(quest).newQuestState(player).setState(State.COMPLETED);
    }

    /** 0 for a quest that is completed; only of one the player has. */
    public static int stepOf(Player player, String quest) {
        return QuestLog.stateOf(player, quest).getCond();
    }

    /** A value that is no number, or that no script writes; only of a quest the player has. */
    public static void write(Player player, String quest, String name, String value) {
        QuestLog.stateOf(player, quest).set(name, value);
    }

    /** What the end of the quest takes from the player. */
    public static int[] itemsOf(String quest) {
        return Objects.requireNonNullElse(find(quest).getRegisteredItemIds(), new int[0]);
    }

    /** All the server knows, by number. */
    public static List<Quest> quests() {
        return IntStream.rangeClosed(1, LAST_NUMBER)
                .mapToObj(ScriptManager.getInstance()::getQuest)
                .filter(Objects::nonNull)
                .toList();
    }

    private static Quest find(String quest) {
        return Objects.requireNonNull(
                ScriptManager.getInstance().getScript(quest), () -> "no script has defined the quest " + quest);
    }
}
