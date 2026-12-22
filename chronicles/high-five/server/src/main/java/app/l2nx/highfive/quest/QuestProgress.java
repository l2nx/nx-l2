/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import java.util.Arrays;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** How far one player is in one quest. Kept in {@link QuestState}, where the old scripts read it too. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class QuestProgress {
    private final Quest quest;
    private final Player player;

    public boolean isStarted() {
        final QuestState state = state();
        return (state != null) && state.isStarted();
    }

    public boolean isCompleted() {
        final QuestState state = state();
        return (state != null) && state.isCompleted();
    }

    public boolean isAtStep(int step, int... more) {
        return isStarted() && ((step() == step) || Arrays.stream(more).anyMatch(other -> step() == other));
    }

    /** 0 until it is set. */
    public int get(QuestCounter counter) {
        final QuestState state = state();
        return state == null ? 0 : state.getInt(counter.name());
    }

    /** Only of a started quest. */
    public void set(QuestCounter counter, int value) {
        state().set(counter.name(), value);
    }

    /** Only of a started quest. */
    int step() {
        return state().getCond();
    }

    void start() {
        quest.getQuestState(player, true).startQuest();
    }

    /** Only of a started quest. */
    public void advanceTo(int step) {
        state().setCond(step, true);
    }

    /** For a quest done once: takes the quest items away and marks it completed. */
    public void finish() {
        state().exitQuest(false, true);
    }

    /** @return {@code null} for a player who never started the quest */
    private QuestState state() {
        return QuestLog.stateOf(player, quest.getName());
    }
}
