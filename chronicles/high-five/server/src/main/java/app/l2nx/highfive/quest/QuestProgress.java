/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.QuestType;
import app.l2nx.highfive.mechanics.script.State;
import java.util.Arrays;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** How far one player is in one quest. Kept in {@link QuestState}, where the old scripts read it too. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class QuestProgress {
    private final Quest quest;
    private final Player player;
    private final boolean daily;

    public boolean isStarted() {
        final QuestState state = state();
        return (state != null) && state.isStarted();
    }

    public boolean isCompleted() {
        final QuestState state = state();
        return (state != null) && state.isCompleted();
    }

    /** Whether the player has the quest, at whatever stage. One that was given up, or ended and can be repeated, they have no more. */
    public boolean everBegan() {
        return state() != null;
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

    /** Whether {@link #remember} has named anybody or anything. */
    public boolean knows(QuestSubject subject) {
        final QuestState state = state();
        return (state != null) && state.isSet(subject.name());
    }

    /** Whether the quest means this one. False until {@link #remember}. */
    public boolean isAbout(QuestSubject subject, UUID id) {
        final QuestState state = state();
        return (state != null) && id.toString().equals(state.get(subject.name()));
    }

    /**
     * Only of a started quest. It forgets who or what it was about before.
     *
     * @param id the one that outlives a restart, as {@code Item.getPersistentId()}
     */
    public void remember(QuestSubject subject, UUID id) {
        state().set(subject.name(), id.toString());
    }

    /** Only of a started quest. */
    int step() {
        return state().getCond();
    }

    /** Whether the player never began the quest, or did a daily one before the last restart of the day. */
    public boolean mayBegin() {
        return !isStarted() && (!isCompleted() || state().isNowAvailable());
    }

    /** Only when the player {@link #mayBegin}. */
    public void start() {
        final QuestState state = quest.getQuestState(player, true);
        if (state.isCompleted()) {
            state.setState(State.CREATED);
        }
        state.startQuest();
    }

    /** At the first step, without a word of the player and without a sound, also once more after its end. Nothing happens to a started one. */
    public void startUnasked() {
        startAtTheFirstStep(true);
    }

    /** As {@link #startUnasked}, until the player leaves the game: that it has begun is not stored. */
    public void startForNow() {
        startAtTheFirstStep(false);
    }

    private void startAtTheFirstStep(boolean stored) {
        final QuestState state = quest.getQuestState(player, true);
        if (!state.isStarted()) {
            state.setState(State.STARTED, stored);
            state.setCond(1);
        }
    }

    /** Only of a started quest. */
    public void advanceTo(int step) {
        state().setCond(step, true);
    }

    /** Without the sound of a new step, which {@code Items.collect} has played with the last trophy. */
    public void advanceQuietlyTo(int step) {
        state().setCond(step, false);
    }

    /** Takes the quest items away and marks the quest completed: for good, or a {@link QuestStart#daily} one until 6:30. */
    public void finish() {
        state().exitQuest(daily ? QuestType.DAILY : QuestType.ONE_TIME, true);
    }

    /** As {@link #finish}, without the sound of a finished quest. */
    public void finishQuietly() {
        state().exitQuest(daily ? QuestType.DAILY : QuestType.ONE_TIME, false);
    }

    /** Takes the quest items away and forgets the quest: the player may begin it again at once. */
    public void finishRepeatable() {
        state().exitQuest(QuestType.REPEATABLE, true);
    }

    /** As {@link #finishRepeatable}, without the sound of a finished quest: the player gave up or failed. */
    public void drop() {
        state().exitQuest(QuestType.REPEATABLE, false);
    }

    /** @return {@code null} for a player who never started the quest */
    private QuestState state() {
        return QuestLog.stateOf(player, quest.getName());
    }
}
