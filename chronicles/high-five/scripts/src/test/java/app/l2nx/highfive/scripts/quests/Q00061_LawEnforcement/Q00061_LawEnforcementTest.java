/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00061_LawEnforcement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00061_LawEnforcementTest {
    private static final String NAME = "Q00061_LawEnforcement";
    private static final int KEKROPUS = 32138;
    private static final int EINDBURGH = 32469;

    private final Bag bag = new Bag();
    private final ScriptPlay play = new ScriptPlay(new Q00061_LawEnforcement(new Quests(), bag));
    private final Player player = play.player();

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "the answer {0}")
    @ValueSource(strings = {"32138-03.html", "32138-09.html"})
    void kekropus_shouldOfferTheStoryAgain_whateverTheAnswerWas(String answer) {
        play.startQuest(player, NAME, 1);

        play.click(player, KEKROPUS, answer);
        play.talk(player, KEKROPUS);
        play.click(player, KEKROPUS, "32138-04.html");

        assertThat(play.pagesOf(player)).containsExactly(answer, answer, "32138-04.html");
    }

    @Test
    void eindburgh_shouldNotReward_whoIsNoInspectorAnyMore() {
        when(player.getPlayerClass()).thenReturn(PlayerClass.BERSERKER);
        play.startQuest(player, NAME, 2);

        play.click(player, EINDBURGH, "32469-02.html");
        play.click(player, EINDBURGH, "32469-08.html");

        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
    }
}
