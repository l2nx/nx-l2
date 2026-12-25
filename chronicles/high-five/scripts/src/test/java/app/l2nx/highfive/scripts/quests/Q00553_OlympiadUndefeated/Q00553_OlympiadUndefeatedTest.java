/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00553_OlympiadUndefeated;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.olympiad.CompetitionType;
import app.l2nx.highfive.olympiad.OlympiadMatchFought;
import app.l2nx.highfive.olympiad.OlympiadRecords;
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
class Q00553_OlympiadUndefeatedTest {
    private static final String NAME = "Q00553_OlympiadUndefeated";
    private static final int MANAGER = 31688;
    private static final int CHEST = 17169;
    private static final int MEDAL = 21874;
    private static final int AFTER_2 = 17244;
    private static final int AFTER_5 = 17245;
    private static final int AFTER_10 = 17246;

    private final Bag bag = new Bag();
    private final OlympiadRecords records = mock(OlympiadRecords.class);
    private MockedStatic<Ranks> ranks;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q00553_OlympiadUndefeated(new Quests(), bag, records));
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
    void tenWinsInARow_shouldBringTheFullReward() {
        begin(7);
        win(1);
        play.talk(player, MANAGER);
        win(1);
        assertThat(bag.content()).isEqualTo(Map.of(AFTER_2, 1L));
        play.talk(player, MANAGER);
        win(3);
        assertThat(bag.content()).isEqualTo(Map.of(AFTER_2, 1L, AFTER_5, 1L));
        play.talk(player, MANAGER);
        win(4);
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        win(1);
        assertThat(bag.has(player, AFTER_10)).isTrue();
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);

        play.talk(player, MANAGER);
        play.talk(player, MANAGER);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31688-03.html",
                        "31688-w0.html",
                        "31688-w1.html",
                        "31688-w2.html",
                        "31688-04.html",
                        "31688-05.html");
        assertThat(bag.count(player, CHEST)).isEqualTo(4);
        assertThat(bag.count(player, MEDAL)).isEqualTo(5);
    }

    @ParameterizedTest(name = "after {0} wins")
    @CsvSource({"2, 1, 0", "4, 1, 0", "5, 2, 3", "9, 2, 3"})
    void manager_shouldPayLess_beforeTheTenthWin(int wins, long chests, long medals) {
        begin(0);
        win(wins);

        play.click(player, MANAGER, "31688-04.html");
        play.click(player, MANAGER, "31688-04.html");

        assertThat(bag.count(player, CHEST)).isEqualTo(chests);
        assertThat(bag.count(player, MEDAL)).isEqualTo(medals);
        assertThat(play.stepOf(player, NAME)).isZero();
    }

    @Test
    void defeat_shouldBeginTheCountAnew() {
        begin(3);
        win(5);

        when(records.defeatsOf(player)).thenReturn(4);
        lose(CompetitionType.CLASSED);
        assertThat(bag.content()).isEmpty();
        win(1);
        assertThat(bag.content()).isEmpty();
        win(1);

        assertThat(bag.content()).isEqualTo(Map.of(AFTER_2, 1L));
    }

    @Test
    void defeatTheOlympiadKnowsOf_shouldBeginTheCountAnew_atTheNextWin() {
        begin(3);
        win(4);

        when(records.defeatsOf(player)).thenReturn(4);
        win(1);

        assertThat(bag.content()).isEmpty();
    }

    @Test
    void defeatTheOlympiadKnowsOf_shouldBeSeenByTheManager() {
        begin(3);
        win(5);

        when(records.defeatsOf(player)).thenReturn(4);
        play.click(player, MANAGER, "31688-04.html");
        play.talk(player, MANAGER);

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player)).containsExactly("31688-03.html", "noquest.htm", "31688-w0.html");
    }

    @Test
    void newPeriodOfTheOlympiad_shouldLeaveTheWins() {
        begin(3);
        win(1);

        when(records.defeatsOf(player)).thenReturn(0);
        win(1);

        assertThat(bag.content()).isEqualTo(Map.of(AFTER_2, 1L));
    }

    @Test
    void tie_shouldLeaveTheWins() {
        begin(3);
        win(1);
        tie(CompetitionType.TEAMS);
        win(1);

        assertThat(bag.content()).isEqualTo(Map.of(AFTER_2, 1L));
    }

    @Test
    void playerOfTheOldQuest_shouldKeepTheCertificates() {
        when(records.defeatsOf(player)).thenReturn(5);
        play.startQuest(player, NAME, 1);
        bag.with(AFTER_2, 1);

        play.talk(player, MANAGER);
        win(1);

        assertThat(play.pagesOf(player)).containsExactly("31688-w1.html");
        assertThat(bag.content()).isEqualTo(Map.of(AFTER_2, 1L));
    }

    @Test
    void lostCertificate_shouldBeGivenAgain() {
        begin(0);
        win(2);
        bag.takeAll(player, AFTER_2);

        play.talk(player, MANAGER);

        assertThat(bag.content()).isEqualTo(Map.of(AFTER_2, 1L));
    }

    private void begin(int defeats) {
        when(records.defeatsOf(player)).thenReturn(defeats);
        play.click(player, MANAGER, "31688-03.html");
    }

    private void win(int matches) {
        for (int match = 0; match < matches; match++) {
            win(CompetitionType.NON_CLASSED);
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
