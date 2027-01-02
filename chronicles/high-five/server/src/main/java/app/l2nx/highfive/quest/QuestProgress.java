/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.model.QuestState;
import app.l2nx.highfive.quest.view.QuestMarked;
import java.util.Arrays;
import java.util.Calendar;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.math.NumberUtils;

/** How far one player is in one quest: the one way to ask and to change a {@link QuestState}. */
@Slf4j
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class QuestProgress {
    /** 0 when no step was skipped; else a bit for each step that was done, and the highest one. */
    static final QuestCounter STEPS_DONE = QuestCounter.named("__compltdStateFlags");

    private static final Items ITEMS = new Items();
    private static final String STEP = "cond";
    private static final String BEGINS_AGAIN = "restartTime";
    private static final String ACCEPTED = "ItemSound.quest_accept";
    private static final String NEXT_STEP = "ItemSound.quest_middle";
    private static final String FINISHED = "ItemSound.quest_finish";
    private static final int RESET_HOUR = 6;
    private static final int RESET_MINUTES = 30;
    private static final int SOME_SKIPPED = 0x80000001;
    private static final int LAST_STEP_OF_THE_MASK = 31;

    private final Quest quest;
    private final Player player;

    public boolean isStarted() {
        return isAt(QuestStage.STARTED);
    }

    public boolean isCompleted() {
        return isAt(QuestStage.COMPLETED);
    }

    private boolean isAt(QuestStage stage) {
        final QuestState state = state();
        return (state != null) && (state.getStage() == stage);
    }

    /** Whether the player has the quest, completed or not. One that was given up, or ended and can be repeated, has left the log. */
    public boolean isInTheLog() {
        return state() != null;
    }

    public boolean isAtStep(int step, int... more) {
        return isStarted() && ((step() == step) || Arrays.stream(more).anyMatch(other -> step() == other));
    }

    /** 0 until it is set. */
    public int get(QuestCounter counter) {
        final String value = valueOf(counter.name());
        if ((value == null) || value.isEmpty()) {
            return 0;
        }

        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            log.info(
                    "Quest {}: the value {} is no number ({}). Char Id: {}",
                    quest.getName(),
                    counter.name(),
                    value,
                    player.getObjectId(),
                    e);
            return 0;
        }
    }

    /** Only of a started quest. */
    public void set(QuestCounter counter, int value) {
        write(counter.name(), Integer.toString(value));
    }

    /** Whether {@link #remember} has named anybody or anything. */
    public boolean knows(QuestSubject subject) {
        return valueOf(subject.name()) != null;
    }

    /** Whether the quest means this one. False until {@link #remember}. */
    public boolean isAbout(QuestSubject subject, UUID id) {
        return id.toString().equals(valueOf(subject.name()));
    }

    /**
     * Only of a started quest. It forgets who or what it was about before.
     *
     * @param id the one that outlives a restart, as {@code Item.getPersistentId()}
     */
    public void remember(QuestSubject subject, UUID id) {
        write(subject.name(), id.toString());
    }

    /** 0 for a quest that is not started; only of one the player has. */
    int step() {
        final QuestState state = state();
        return state.getStage() == QuestStage.STARTED
                ? NumberUtils.toInt(state.getValues().get(STEP))
                : 0;
    }

    /** Whether the player never began the quest, or did a daily one before the last restart of the day. */
    public boolean mayBegin() {
        return !isStarted() && (!isCompleted() || isNowAvailable());
    }

    private boolean isNowAvailable() {
        final String again = valueOf(BEGINS_AGAIN);
        return (again != null) && (Long.parseLong(again) <= ClockBridge.wallMillis());
    }

    /** Only when the player {@link #mayBegin}. */
    public void start() {
        QuestLog.stateOrNew(player, quest);
        if (isCompleted()) {
            enter(QuestStage.CREATED, true);
        }
        if (!isStarted()) {
            write(STEP, "1");
            enter(QuestStage.STARTED, true);
            player.tell(new SoundPlayed(ACCEPTED));
        }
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
        QuestLog.stateOrNew(player, quest);
        if (!isStarted()) {
            enter(QuestStage.STARTED, stored);
            write(STEP, "1");
        }
    }

    /** Only of a started quest. */
    public void advanceTo(int step) {
        if (state().getStage() == QuestStage.STARTED) {
            write(STEP, Integer.toString(step));
            player.tell(new SoundPlayed(NEXT_STEP));
        }
    }

    /** Without the sound of a new step, which {@code Items.collect} has played with the last trophy. */
    public void advanceQuietlyTo(int step) {
        if (state().getStage() == QuestStage.STARTED) {
            write(STEP, Integer.toString(step));
        }
    }

    /** Takes the quest items away and marks the quest completed: for good, or a {@link QuestStart#daily} one until 6:30. */
    public void finish() {
        finishQuietly();
        player.tell(new SoundPlayed(FINISHED));
    }

    /** As {@link #finish}, without the sound of a finished quest. */
    public void finishQuietly() {
        end(false);
        if (quest.isDaily()) {
            closeUntilTheNextDay();
        }
    }

    private void closeUntilTheNextDay() {
        final Calendar again = ClockBridge.calendar();
        if (again.get(Calendar.HOUR_OF_DAY) >= RESET_HOUR) {
            again.add(Calendar.DATE, 1);
        }

        again.set(Calendar.HOUR_OF_DAY, RESET_HOUR);
        again.set(Calendar.MINUTE, RESET_MINUTES);
        write(BEGINS_AGAIN, String.valueOf(again.getTimeInMillis()));
    }

    /** Takes the quest items away and forgets the quest: the player may begin it again at once. */
    public void finishRepeatable() {
        drop();
        player.tell(new SoundPlayed(FINISHED));
    }

    /** As {@link #finishRepeatable}, without the sound of a finished quest: the player gave up or failed. */
    public void drop() {
        end(true);
    }

    /**
     * Takes the quest items away, without a sound; nothing for a quest that is not started.
     *
     * @param forgets whether the quest leaves the log; else it stays completed, a daily one too
     */
    void end(boolean forgets) {
        final QuestState state = state();
        if (state.getStage() != QuestStage.STARTED) {
            return;
        }

        ITEMS.takeAll(player, quest.getItems());

        if (forgets) {
            QuestLog.remove(player, quest.getName());
            QuestLog.show(player);
        } else {
            enter(QuestStage.COMPLETED, true);
        }

        state.getValues().clear();
    }

    /** @param stored else the row of the stage stays as it is */
    void enter(QuestStage stage, boolean stored) {
        final QuestState state = state();
        if (state.getStage() == stage) {
            return;
        }

        state.setStage(stage);
        if (stored) {
            state.setStoredStage(stage);
        }

        QuestLog.show(player);
    }

    /** Another step is told to the client. One that is no number counts as 0. */
    void write(String name, String value) {
        final String old = state().getValues().put(name, value);
        if (STEP.equals(name)) {
            moveTo(NumberUtils.toInt(value), NumberUtils.toInt(old));
        }
    }

    private void moveTo(int step, int old) {
        if (step == old) {
            return;
        }

        keepStepsDone(step, old);
        QuestLog.show(player);

        if (step > 0) {
            player.tell(QuestMarked.builder().questId(quest.getId()).step(step).build());
        }
    }

    /** The client shows which steps were skipped. The first one never counts as skipped, and a step after the 31st has no bit. */
    private void keepStepsDone(int step, int old) {
        int done = 0;
        if ((step < 3) || (step > LAST_STEP_OF_THE_MASK)) {
            state().getValues().remove(STEPS_DONE.name());
        } else {
            done = get(STEPS_DONE);
        }

        if (done == 0) {
            if (step > (old + 1)) {
                // All steps up to the old one were done, and this one is.
                set(STEPS_DONE, SOME_SKIPPED | ((1 << old) - 1) | (1 << (step - 1)));
            }
        } else if (step < old) {
            // Back to an earlier step: the later ones are forgotten.
            final int earlier = (1 << step) - 1;
            if ((done & earlier) == earlier) {
                state().getValues().remove(STEPS_DONE.name());
            } else {
                set(STEPS_DONE, SOME_SKIPPED | (done & earlier));
            }
        } else {
            set(STEPS_DONE, done | (1 << (step - 1)));
        }
    }

    /** @return {@code null} when the player does not have the quest, or the quest no such value */
    private String valueOf(String name) {
        final QuestState state = state();
        return state == null ? null : state.getValues().get(name);
    }

    /** @return {@code null} for a player who never started the quest */
    private QuestState state() {
        return QuestLog.stateOf(player, quest.getName());
    }
}
