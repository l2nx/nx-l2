/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.quest.view.QuestMarked;

/**
 * What a game master changes in the quests of a player and a script may not. An order for a quest the player does not have does nothing.
 * World loop only.
 */
public final class QuestEdits {
    private QuestEdits() {}

    /** @return {@code null} when no quest has the number */
    public static String nameOf(int questId) {
        final Quest quest = ScriptManager.getInstance().getQuest(questId);
        return quest == null ? null : quest.getName();
    }

    /**
     * At the first step, with nothing of what the player had of the quest before.
     *
     * @param questId of a quest there is, see {@link #nameOf}
     */
    public static void begin(Player player, int questId) {
        final QuestState state = anew(player, questId);
        state.setState(State.STARTED);
        state.setCond(1);
        show(player, state);
    }

    /**
     * Neither started nor completed, with nothing of what the player had of the quest before. It is not stored until it gets a value.
     *
     * @param questId of a quest there is, see {@link #nameOf}
     */
    public static void open(Player player, int questId) {
        show(player, anew(player, questId));
    }

    /**
     * As its script would end it, without a sound; nothing for a quest that is not started.
     *
     * @param forgets whether the player may begin it again; else it stays completed
     */
    public static void end(Player player, String quest, boolean forgets) {
        final QuestState state = QuestLog.stateOf(player, quest);
        if (state != null) {
            state.exitQuest(forgets);
        }
    }

    /** Ends the quest when it is started, and takes it out of the log at whatever stage. */
    public static void delete(Player player, String quest) {
        final QuestState state = QuestLog.stateOf(player, quest);
        if (state != null) {
            state.exitQuest(true);
            QuestLog.remove(player, quest);
            show(player, state);
        }
    }

    public static void write(Player player, String quest, String name, String value) {
        final QuestState state = QuestLog.stateOf(player, quest);
        if (state != null) {
            state.set(name, value);
            show(player, state);
        }
    }

    public static void erase(Player player, String quest, String name) {
        final QuestState state = QuestLog.stateOf(player, quest);
        if (state != null) {
            state.unset(name);
            show(player, state);
        }
    }

    /** @return {@code null} for a quest the player does not have */
    public static QuestStage stageOf(Player player, String quest) {
        final QuestState state = QuestLog.stateOf(player, quest);
        if (state == null) {
            return null;
        }
        if (state.isStarted()) {
            return QuestStage.STARTED;
        }
        return state.isCompleted() ? QuestStage.COMPLETED : QuestStage.CREATED;
    }

    /** @return {@code null} when the player does not have the quest, or the quest no such value */
    public static String valueOf(Player player, String quest, String name) {
        final QuestState state = QuestLog.stateOf(player, quest);
        return state == null ? null : state.get(name);
    }

    private static QuestState anew(Player player, int questId) {
        return ScriptManager.getInstance().getQuest(questId).newQuestState(player);
    }

    private static void show(Player player, QuestState changed) {
        QuestLog.show(player);
        player.tell(QuestMarked.builder()
                .questId(changed.getQuest().getId())
                .step(changed.getCond())
                .build());
    }
}
