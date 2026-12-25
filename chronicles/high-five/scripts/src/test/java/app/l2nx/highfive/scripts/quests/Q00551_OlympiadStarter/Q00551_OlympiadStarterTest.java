/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00551_OlympiadStarter;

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
class Q00551_OlympiadStarterTest {
    private static final String NAME = "Q00551_OlympiadStarter";
    private static final int MANAGER = 31688;
    private static final int CHEST = 17169;
    private static final int MEDAL = 21874;
    private static final int AFTER_3 = 17238;
    private static final int AFTER_5 = 17239;
    private static final int AFTER_10 = 17240;

    private final Bag bag = new Bag();
    private MockedStatic<Ranks> ranks;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q00551_OlympiadStarter(new Quests(), bag));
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

    /** However it ends. */
    @Test
    void tenMatches_shouldBringTheFullReward() {
        play.startQuest(player, NAME, 1);
        fight(2);
        play.talk(player, MANAGER);
        assertThat(bag.content()).isEmpty();
        fight(1);
        assertThat(bag.content()).isEqualTo(Map.of(AFTER_3, 1L));
        fight(2);
        assertThat(bag.content()).isEqualTo(Map.of(AFTER_3, 1L, AFTER_5, 1L));
        fight(4);
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        fight(1);
        assertThat(bag.has(player, AFTER_10)).isTrue();
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
        fight(1);

        play.talk(player, MANAGER);
        play.talk(player, MANAGER);

        assertThat(play.pagesOf(player)).containsExactly("31688-06.html", "31688-04.html", "31688-05.html");
        assertThat(bag.count(player, CHEST)).isEqualTo(4);
        assertThat(bag.count(player, MEDAL)).isEqualTo(5);
    }

    @ParameterizedTest(name = "after {0} matches")
    @CsvSource({"3, 1, 0", "4, 1, 0", "5, 2, 3", "9, 2, 3"})
    void manager_shouldPayLess_beforeTheTenthMatch(int matches, long chests, long medals) {
        play.startQuest(player, NAME, 1);
        fight(matches);

        play.talk(player, MANAGER);
        play.click(player, MANAGER, "31688-04.html");
        play.click(player, MANAGER, "31688-04.html");

        assertThat(play.pagesOf(player)).startsWith("31688-07.html", "31688-04.html");
        assertThat(bag.count(player, CHEST)).isEqualTo(chests);
        assertThat(bag.count(player, MEDAL)).isEqualTo(medals);
        assertThat(play.stepOf(player, NAME)).isZero();
    }

    @Test
    void manager_shouldPayNothing_beforeTheThirdMatch() {
        play.startQuest(player, NAME, 1);
        fight(2);

        play.click(player, MANAGER, "31688-04.html");

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
    }

    @Test
    void lostCertificates_shouldBeGivenAgain() {
        play.startQuest(player, NAME, 1);
        fight(5);
        bag.takeAll(player, AFTER_3);
        bag.takeAll(player, AFTER_5);

        play.talk(player, MANAGER);

        assertThat(bag.content()).isEqualTo(Map.of(AFTER_3, 1L, AFTER_5, 1L));
        assertThat(play.pagesOf(player)).containsExactly("31688-07.html");
    }

    @Test
    void match_shouldCountForWhoIsOnTheQuestOnly() {
        fight(3);

        assertThat(bag.content()).isEmpty();
    }

    private void fight(int matches) {
        for (int match = 0; match < matches; match++) {
            switch (match % 3) {
                case 0 -> win(CompetitionType.TEAMS);
                case 1 -> lose(CompetitionType.CLASSED);
                default -> tie(CompetitionType.NON_CLASSED);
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
