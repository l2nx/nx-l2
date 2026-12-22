/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.question;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class QuestionsTest {
    private final Player player = WorldTestObjects.player(1);
    private final Player other = WorldTestObjects.player(2);
    private final List<String> answers = new ArrayList<>();

    @Test
    void answer_shouldCountOnce() {
        ask("trade", String.class, null);

        answer(player, 1, true);
        answer(player, 1, true);

        assertThat(answers).containsExactly("trade true");
    }

    @Test
    void answer_shouldTellANo() {
        ask("trade", String.class, null);

        answer(player, 1, false);

        assertThat(answers).containsExactly("trade false");
    }

    @Test
    void answer_shouldCount_whileItIsOnItsWay_andNotLater() {
        ask("first", String.class, Duration.ofSeconds(30));
        ask("second", Integer.class, Duration.ofSeconds(30));

        WorldLoopExtension.passAfter(Duration.ofSeconds(34));
        answer(player, 1, true);
        WorldLoopExtension.passAfter(Duration.ofSeconds(2));
        answer(player, 2, true);

        assertThat(answers).containsExactly("first true");
    }

    @Test
    void answer_shouldDoNothing_whenThatWasNotAsked() {
        ask("trade", String.class, null);

        answer(other, 1, true);
        answer(player, 2, true);
        answer(player, 0, true);

        assertThat(answers).isEmpty();
    }

    @Test
    void ask_shouldLeaveTheQuestionOfAnotherAskerOpen() {
        ask("trade", String.class, null);
        ask("marry", Integer.class, null);

        answer(player, 1, true);
        answer(player, 2, true);

        assertThat(answers).containsExactly("trade true", "marry true");
    }

    @Test
    void answer_shouldCountOnlyForItsOwnQuestion_whenTwoAreOpen() {
        ask("order", String.class, null);
        ask("marry", Integer.class, null);

        answer(player, 1, false);
        answer(player, 2, true);

        assertThat(answers).containsExactly("order false", "marry true");
    }

    @Test
    void ask_shouldTakeThePlaceOfTheEarlierOne_andTakeNoAnswerForIt() {
        ask("earlier", String.class, null);
        ask("newer", String.class, null);

        answer(player, 1, true);
        assertThat(answers).isEmpty();
        answer(player, 2, true);

        assertThat(answers).containsExactly("newer true");
    }

    private void ask(String name, Class<?> asker, Duration time) {
        WorldLoopExtension.runInPass(() -> Questions.ask(
                player,
                Question.inWords(name)
                        .asker(asker)
                        .time(time)
                        .answered(yes -> answers.add(name + " " + yes))
                        .build()));
    }

    private void answer(Player from, int number, boolean yes) {
        WorldLoopExtension.runInPass(() -> Questions.answer(from, number, yes));
    }
}
