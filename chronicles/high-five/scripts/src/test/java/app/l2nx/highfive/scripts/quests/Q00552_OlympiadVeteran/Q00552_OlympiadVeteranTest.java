/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00552_OlympiadVeteran;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.olympiad.CompetitionType;
import app.l2nx.highfive.olympiad.OlympiadMatchFought;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00552_OlympiadVeteranTest {
    private static final String NAME = "Q00552_OlympiadVeteran";
    private static final int MANAGER = 31688;
    private static final int CHEST = 17169;

    private final Bag bag = new Bag();
    private MockedStatic<Ranks> ranks;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q00552_OlympiadVeteran(new Quests(), bag));
        player = play.player();
        when(player.getLevel()).thenReturn(75);
        ranks = mockStatic(Ranks.class);
        ranks.when(() -> Ranks.isNoble(player)).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        ranks.close();
        play.close();
    }

    @ParameterizedTest(name = "level {0}, noble: {1}")
    @CsvSource({
        "74, true, 31688-00.htm, 31688-00.htm",
        "75, false, 31688-00.htm, 31688-00.htm",
        "75, true, 31688-01.htm, 31688-03.html"
    })
    void manager_shouldAskForANobleOfLevel75(int level, boolean noble, String offer, String answer) {
        when(player.getLevel()).thenReturn(level);
        ranks.when(() -> Ranks.isNoble(player)).thenReturn(noble);

        play.talk(player, MANAGER);
        play.click(player, MANAGER, "31688-03.html");

        assertThat(play.pagesOf(player)).containsExactly(offer, answer);
    }

    @Test
    void fiveMatchesOfEachKind_shouldBringTheFullReward() {
        play.startQuest(player, NAME, 1);
        play.talk(player, MANAGER);
        fight(CompetitionType.TEAMS, 4);
        assertThat(bag.content()).isEmpty();
        fight(CompetitionType.TEAMS, 2);
        assertThat(bag.content()).isEqualTo(Map.of(17241, 1L));
        play.talk(player, MANAGER);
        fight(CompetitionType.NON_CLASSED, 5);
        play.talk(player, MANAGER);
        fight(CompetitionType.CLASSED, 4);
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        fight(CompetitionType.CLASSED, 1);
        assertThat(bag.content()).isEqualTo(Map.of(17241, 1L, 17242, 1L, 17243, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);

        play.talk(player, MANAGER);
        play.talk(player, MANAGER);

        assertThat(play.pagesOf(player))
                .containsExactly("31688-s0.html", "31688-s1.html", "31688-s2.html", "31688-04.html", "31688-05.html");
        assertThat(bag.count(player, CHEST)).isEqualTo(4);
    }

    @ParameterizedTest(name = "five matches of {0} and of {1}")
    @CsvSource({"TEAMS, , 1", "CLASSED, , 1", "NON_CLASSED, , 1", "TEAMS, CLASSED, 2", "CLASSED, NON_CLASSED, 2"})
    void manager_shouldPayAChestForEachKind(CompetitionType one, CompetitionType another, long chests) {
        play.startQuest(player, NAME, 1);
        fight(one, 5);
        if (another != null) {
            fight(another, 5);
        }

        play.click(player, MANAGER, "31688-04.html");
        play.click(player, MANAGER, "31688-04.html");

        assertThat(bag.count(player, CHEST)).isEqualTo(chests);
        assertThat(play.stepOf(player, NAME)).isZero();
    }

    @Test
    void manager_shouldPayNothing_forFourMatchesOfEachKind() {
        play.startQuest(player, NAME, 1);
        for (CompetitionType type : CompetitionType.values()) {
            fight(type, 4);
        }

        play.click(player, MANAGER, "31688-04.html");

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
    }

    @Test
    void fullReward_shouldBeDue_whenACertificateIsLostBeforeTheLastMatch() {
        play.startQuest(player, NAME, 1);
        fight(CompetitionType.TEAMS, 5);
        fight(CompetitionType.NON_CLASSED, 5);
        bag.takeAll(player, 17241);
        fight(CompetitionType.CLASSED, 5);

        play.talk(player, MANAGER);

        assertThat(play.pagesOf(player)).containsExactly("31688-04.html");
        assertThat(bag.count(player, CHEST)).isEqualTo(4);
    }

    @Test
    void lostCertificate_shouldBeGivenAgain() {
        play.startQuest(player, NAME, 1);
        fight(CompetitionType.TEAMS, 5);
        bag.takeAll(player, 17241);

        play.talk(player, MANAGER);

        assertThat(bag.content()).isEqualTo(Map.of(17241, 1L));
    }

    /** However it ends. */
    private void fight(CompetitionType type, int matches) {
        for (int match = 0; match < matches; match++) {
            switch (match % 3) {
                case 0 -> win(type);
                case 1 -> lose(type);
                default -> tie(type);
            }
        }
    }

    private void win(CompetitionType type) {
        play.happens(OlympiadMatchFought.builder()
                .type(type)
                .winners(List.of(player))
                .losers(List.of())
                .tied(List.of())
                .build());
    }

    private void lose(CompetitionType type) {
        play.happens(OlympiadMatchFought.builder()
                .type(type)
                .winners(List.of())
                .losers(List.of(player))
                .tied(List.of())
                .build());
    }

    private void tie(CompetitionType type) {
        play.happens(OlympiadMatchFought.builder()
                .type(type)
                .winners(List.of())
                .losers(List.of())
                .tied(List.of(player))
                .build());
    }
}
