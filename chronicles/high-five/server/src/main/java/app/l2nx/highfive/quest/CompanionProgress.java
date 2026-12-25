/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/**
 * The quest of another player, as somebody who helps them may see and change it: one step on from the step it is at,
 * nothing else. See {@link Quests#ofCompanion}.
 */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class CompanionProgress {
    private final QuestProgress progress;

    public boolean isAtStep(int step, int... more) {
        return progress.isAtStep(step, more);
    }

    /** 0 until it is set. */
    public int get(QuestCounter counter) {
        return progress.get(counter);
    }

    /**
     * Ask {@link #isAtStep} before the helper pays for it.
     *
     * @return {@code false} for a companion who is at another step: nothing changes then
     */
    public boolean advance(int from, int to) {
        if (!progress.isAtStep(from)) {
            return false;
        }

        progress.advanceTo(to);
        return true;
    }
}
