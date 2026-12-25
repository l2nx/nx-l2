/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RiddleTest {
    private final Riddle riddle = new Riddle(QuestCounter.named("rightPlaces"), 3);
    private final QuestProgress progress = mock(QuestProgress.class);
    private int noted;

    @BeforeEach
    void setUp() {
        when(progress.get(any())).thenAnswer(call -> noted);
        doAnswer(call -> noted = call.getArgument(1)).when(progress).set(any(), anyInt());
    }

    @Test
    void isSolved_shouldNeedOneTryThatIsAllRight() {
        answer(true, false, true);
        assertThat(riddle.isSolved(progress)).isFalse();
        answer(false, true, true);
        assertThat(riddle.isSolved(progress)).isFalse();

        answer(true, true, true);
        assertThat(riddle.isSolved(progress)).isTrue();
    }

    @Test
    void isSolved_shouldForgetTheRiddleBefore() {
        answer(true, true, true);

        answer(false, false, true);

        assertThat(riddle.isSolved(progress)).isFalse();
    }

    /** The page of a place may still be open after the next one. */
    @Test
    void answer_shouldReplaceTheOneBefore_atTheSamePlace() {
        answer(true, true, true);

        riddle.answer(progress, 1, false);

        assertThat(riddle.isSolved(progress)).isFalse();
    }

    private void answer(boolean... places) {
        for (int place = 0; place < places.length; place++) {
            riddle.answer(progress, place, places[place]);
        }
    }
}
