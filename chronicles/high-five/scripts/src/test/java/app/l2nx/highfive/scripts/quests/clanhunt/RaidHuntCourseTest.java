/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.clanhunt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clan.ClanReputation;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00508_AClansReputation.Q00508_AClansReputation;
import app.l2nx.highfive.scripts.quests.Q00509_AClansFame.Q00509_AClansFame;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

/** Each raid boss of both hunts. */
@ParameterizedClass(name = "{0}, target {4}")
@MethodSource("targets")
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RaidHuntCourseTest {
    @Parameter(0)
    private String name;

    @Parameter(1)
    private Function<RaidHuntCourse, Script> script;

    @Parameter(2)
    private int npc;

    @Parameter(3)
    private int minClanLevel;

    @Parameter(4)
    private int number;

    @Parameter(5)
    private int boss;

    @Parameter(6)
    private int trophy;

    @Parameter(7)
    private int points;

    @Parameter(8)
    private String quitPage;

    @Parameter(9)
    private String deposedPage;

    private final Bag bag = spy(new Bag());
    private final ClanReputation reputation = mock(ClanReputation.class);
    private final Clan clan = mock(Clan.class);
    private final MockedStatic<Radar> radar = mockStatic(Radar.class);
    private ScriptPlay play;
    private Player leader;
    private Player member;

    static Stream<Arguments> targets() {
        final Function<RaidHuntCourse, Script> reputation = Q00508_AClansReputation::new;
        final Function<RaidHuntCourse, Script> fame = Q00509_AClansFame::new;
        final String ofReputation = "Q00508_AClansReputation";
        final String ofFame = "Q00509_AClansFame";
        return Stream.of(
                arguments(ofReputation, reputation, 30868, 5, 1, 25252, 8277, 560, "30868-7.html", "30868-8.html"),
                arguments(ofReputation, reputation, 30868, 5, 2, 25478, 14883, 584, "30868-7.html", "30868-8.html"),
                arguments(ofReputation, reputation, 30868, 5, 3, 25255, 8280, 602, "30868-7.html", "30868-8.html"),
                arguments(ofReputation, reputation, 30868, 5, 4, 25245, 8281, 784, "30868-7.html", "30868-8.html"),
                arguments(ofReputation, reputation, 30868, 5, 5, 25051, 8282, 558, "30868-7.html", "30868-8.html"),
                arguments(ofReputation, reputation, 30868, 5, 6, 25524, 8494, 768, "30868-7.html", "30868-8.html"),
                arguments(ofFame, fame, 31331, 6, 1, 25290, 8489, 1378, "31331-5.html", "31331-6.html"),
                arguments(ofFame, fame, 31331, 6, 2, 25293, 8490, 1378, "31331-5.html", "31331-6.html"),
                arguments(ofFame, fame, 31331, 6, 3, 25523, 8491, 1070, "31331-5.html", "31331-6.html"),
                arguments(ofFame, fame, 31331, 6, 4, 25322, 8492, 782, "31331-5.html", "31331-6.html"));
    }

    @BeforeEach
    void setUp() {
        final Quests quests = new Quests();
        when(reputation.buyWithItems(any(), anyInt(), anyLong(), anyInt()))
                .thenAnswer(call ->
                        bag.take(call.<Player>getArgument(0), call.<Integer>getArgument(1), call.<Long>getArgument(2)));
        play = new ScriptPlay(script.apply(new RaidHuntCourse(quests, bag, new ClanHunts(quests, bag, reputation))));
        leader = play.player();
        member = play.player();
        when(clan.getLevel()).thenReturn(minClanLevel);
        when(clan.getLeaderPlayer()).thenReturn(leader);
        when(leader.getClan()).thenReturn(clan);
        when(leader.isClanLeader()).thenReturn(true);
        when(member.getClan()).thenReturn(clan);
    }

    @AfterEach
    void tearDown() {
        radar.close();
        play.close();
    }

    private void choose() {
        play.startQuest(leader, name, 1);
        play.click(leader, npc, npc + "-" + number + ".html");
    }

    @Test
    void quest_shouldBeForTheLeader_ofAClanOfThisLevel() {
        play.talk(member, npc);
        when(clan.getLevel()).thenReturn(minClanLevel - 1);
        play.talk(leader, npc);
        when(clan.getLevel()).thenReturn(minClanLevel);
        play.talk(leader, npc);
        play.click(leader, npc, npc + "-0.html");

        assertThat(play.pagesOf(member)).containsExactly(npc + "-0a.htm");
        assertThat(play.pagesOf(leader)).containsExactly(npc + "-0a.htm", npc + "-0b.htm", npc + "-0.html");
        assertThat(play.stepOf(leader, name)).isEqualTo(1);
    }

    @Test
    void trophy_shouldRaiseTheReputationOnce_andTheHuntGoesOn() {
        choose();
        radar.verify(() -> Radar.flag(any(), anyInt(), anyInt(), anyInt()));

        play.talk(leader, npc);
        play.kill(leader, boss);
        play.kill(leader, boss);
        assertThat(bag.count(leader, trophy)).as("one at a time").isEqualTo(1);
        play.talk(leader, npc);
        play.talk(leader, npc);

        verify(reputation).buyWithItems(leader, trophy, 1, points);
        assertThat(play.pagesOf(leader))
                .containsExactly(
                        npc + "-" + number + ".html",
                        npc + "-" + number + "a.html",
                        npc + "-" + number + "b.html",
                        npc + "-" + number + "a.html");
        play.kill(leader, boss);
        assertThat(bag.count(leader, trophy)).isEqualTo(1);
    }

    @ParameterizedTest(name = "the leader stands near: {0}")
    @ValueSource(booleans = {true, false})
    void trophy_shouldGoToTheLeader_whenAMemberKills(boolean near) {
        choose();
        when(leader.getX()).thenReturn(near ? 0 : 100_000);

        play.kill(member, boss);

        verify(bag, times(near ? 1 : 0)).giveQuestItem(leader, trophy, 1);
        verify(bag, never()).giveQuestItem(member, trophy, 1);
    }

    @Test
    void trophy_shouldGoToTheLeader_whoHasFallenInTheFight() {
        choose();
        when(leader.isDead()).thenReturn(true);

        play.kill(member, boss);

        verify(bag).giveQuestItem(leader, trophy, 1);
    }

    @Test
    void trophy_shouldNotFall_whenTheLeaderIsNotInTheGame_orTheKillerHasNoClan() {
        choose();
        when(clan.getLeaderPlayer()).thenReturn(null);
        play.kill(member, boss);
        when(member.getClan()).thenReturn(null);
        play.kill(member, boss);

        assertThat(bag.content()).isEmpty();
    }

    @Test
    void trophy_shouldNotFall_untilThisBossIsChosen() {
        play.startQuest(leader, name, 1);
        play.kill(leader, boss);
        play.click(leader, npc, npc + "-" + (number == 1 ? 2 : 1) + ".html");
        play.kill(leader, boss);

        assertThat(bag.content()).isEmpty();
    }

    @Test
    void npc_shouldOfferTheChoice_whenNoneWasMade() {
        play.startQuest(leader, name, 1);

        play.talk(leader, npc);

        assertThat(play.pagesOf(leader)).containsExactly(npc + "-0.html");
    }

    @Test
    void whoLeadsNoClanAnyMore_shouldLoseTheQuest() {
        choose();
        play.kill(leader, boss);
        when(leader.isClanLeader()).thenReturn(false);

        play.talk(leader, npc);
        play.talk(leader, npc);

        verify(reputation, never()).buyWithItems(any(), anyInt(), anyLong(), anyInt());
        assertThat(play.pagesOf(leader)).containsExactly(npc + "-" + number + ".html", deposedPage, npc + "-0a.htm");
    }

    @Test
    void whoQuits_shouldBeAbleToBeginAgain() {
        choose();

        play.click(leader, npc, quitPage);
        play.talk(leader, npc);

        assertThat(play.pagesOf(leader)).containsExactly(npc + "-" + number + ".html", quitPage, npc + "-0b.htm");
    }
}
