/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.quest.model.QuestState;
import app.l2nx.highfive.quest.view.QuestMarked;

/**
 * What a game master changes in the quests of a player and a script may not. An order for a quest the player does not have does nothing.
 * World loop only.
 */
public final class QuestEdits {
    private QuestEdits() {}

    /** @return {@code null} when no quest has the number */
    public static String nameOf(int questId) {
        final Quest quest = Quests.current().find(questId);
        return quest == null ? null : quest.getName();
    }

    /**
     * At the first step, with nothing of what the player had of the quest before.
     *
     * @param questId of a quest there is, see {@link #nameOf}
     */
    public static void begin(Player player, int questId) {
        final QuestProgress progress = anew(player, questId);
        progress.startUnasked();
        show(player, questId, progress.step());
    }

    /**
     * Neither started nor completed, with nothing of what the player had of the quest before. It is not stored until it gets a value.
     *
     * @param questId of a quest there is, see {@link #nameOf}
     */
    public static void open(Player player, int questId) {
        anew(player, questId);
        show(player, questId, 0);
    }

    /**
     * As its script would end it, without a sound; nothing for a quest that is not started.
     *
     * @param forgets whether the player may begin it again; else it stays completed
     */
    public static void end(Player player, String quest, boolean forgets) {
        final QuestState state = QuestLog.stateOf(player, quest);
        if (state != null) {
            new QuestProgress(state.getQuest(), player).end(forgets);
        }
    }

    /** Ends the quest when it is started, and takes it out of the log at whatever stage. */
    public static void delete(Player player, String quest) {
        final QuestState state = QuestLog.stateOf(player, quest);
        if (state != null) {
            new QuestProgress(state.getQuest(), player).drop();
            QuestLog.remove(player, quest);
            show(player, state.getQuest().getId(), 0);
        }
    }

    public static void write(Player player, String quest, String name, String value) {
        final QuestState state = QuestLog.stateOf(player, quest);
        if (state != null) {
            final QuestProgress progress = new QuestProgress(state.getQuest(), player);
            progress.write(name, value);
            show(player, state.getQuest().getId(), progress.step());
        }
    }

    public static void erase(Player player, String quest, String name) {
        final QuestState state = QuestLog.stateOf(player, quest);
        if (state != null) {
            state.getValues().remove(name);
            show(player, state.getQuest().getId(), new QuestProgress(state.getQuest(), player).step());
        }
    }

    /** @return {@code null} for a quest the player does not have */
    public static QuestStage stageOf(Player player, String quest) {
        final QuestState state = QuestLog.stateOf(player, quest);
        return state == null ? null : state.getStage();
    }

    /** @return {@code null} when the player does not have the quest, or the quest no such value */
    public static String valueOf(Player player, String quest, String name) {
        final QuestState state = QuestLog.stateOf(player, quest);
        return state == null ? null : state.getValues().get(name);
    }

    private static QuestProgress anew(Player player, int questId) {
        final Quest quest = Quests.current().find(questId);
        QuestLog.anew(player, quest);
        return new QuestProgress(quest, player);
    }

    private static void show(Player player, int questId, int step) {
        QuestLog.show(player);
        player.tell(QuestMarked.builder().questId(questId).step(step).build());
    }
}
