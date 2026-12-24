/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10289_FadeToBlack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q10289_FadeToBlackTest {
    private static final String NAME = "Q10289_FadeToBlack";
    private static final int GREYMORE = 32757;
    private static final int ANAYS = 25701;
    private static final int KILL_ANAYS = 1;
    private static final int RETURN_WITH_DARKNESS = 2;
    private static final int RETURN_WITH_SPLENDOR = 3;

    /** Never the one far away, who would take the good mark along. */
    @Test
    void anays_shouldGiveTheGoodMarkToOneOfThoseWhoAreThere() {
        try (ScriptPlay play = new ScriptPlay(new Q10289_FadeToBlack(new Quests(), new Bag()))) {
            final Player killer = play.player();
            final Player member = play.player();
            final Player farAway = play.player();
            when(farAway.getX()).thenReturn(50_000);
            final Player elsewhere = play.player();
            when(elsewhere.getInstanceId()).thenReturn(7);
            final List<Player> party = List.of(farAway, killer, elsewhere, member);
            join(party);
            final Set<Player> lucky = new HashSet<>();

            for (int i = 0; i < 50; i++) {
                party.forEach(player -> play.startQuest(player, NAME, KILL_ANAYS));
                play.kill(killer, ANAYS);

                assertThat(play.stepOf(farAway, NAME)).isEqualTo(KILL_ANAYS);
                assertThat(play.stepOf(elsewhere, NAME)).isEqualTo(KILL_ANAYS);
                assertThat(List.of(play.stepOf(killer, NAME), play.stepOf(member, NAME)))
                        .containsExactlyInAnyOrder(RETURN_WITH_DARKNESS, RETURN_WITH_SPLENDOR);
                lucky.add(play.stepOf(killer, NAME) == RETURN_WITH_SPLENDOR ? killer : member);
            }

            assertThat(lucky).containsExactlyInAnyOrder(killer, member);
        }
    }

    @ParameterizedTest(name = "choice {0}: recipe {1}")
    @CsvSource({"23, 15787", "24, 15788", "25, 15789"})
    void greymore_shouldGiveTheRecipeOfTheChoice(String choice, int recipe) {
        final Items items = mock(Items.class);
        when(items.has(any(), anyInt())).thenReturn(true);
        try (ScriptPlay play = new ScriptPlay(new Q10289_FadeToBlack(new Quests(), items))) {
            final Player player = play.player();
            play.startQuest(player, NAME, RETURN_WITH_SPLENDOR);

            play.click(player, GREYMORE, choice);

            verify(items).reward(player, recipe, 1);
        }
    }

    private static void join(List<Player> members) {
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(members))
                .when(party)
                .collectMembers(any());
        members.forEach(member -> when(member.getParty()).thenReturn(party));
    }
}
