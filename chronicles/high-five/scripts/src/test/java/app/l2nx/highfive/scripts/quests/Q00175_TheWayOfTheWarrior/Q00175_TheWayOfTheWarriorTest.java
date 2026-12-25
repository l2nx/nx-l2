/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00175_TheWayOfTheWarrior;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import app.l2nx.highfive.world.casting.Casting;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00175_TheWayOfTheWarriorTest {
    private static final String NAME = "Q00175_TheWayOfTheWarrior";
    private static final int PERWAN = 32133;
    private static final int KEKROPUS = 32138;
    private static final int WEREWOLF = 22235;
    private static final int TAIL = 9807;
    private static final int CLAW = 9808;

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final Casting casting = mock(Casting.class);
    private MockedStatic<Replication> replication;
    private MockedStatic<NewbieGuide> guide;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        replication = mockStatic(Replication.class);
        guide = mockStatic(NewbieGuide.class);
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00175_TheWayOfTheWarrior(quests, bag, casting));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"HUMAN, 10, 32138-04.htm", "KAMAEL, 9, 32138-03.htm", "KAMAEL, 10, 32138-01.htm"})
    void kekropus_shouldAskKamael_fromLevel10(Race race, int level, String page) {
        be(race, level);

        play.talk(player, KEKROPUS);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    /** Each talk and each link that leads on is played twice. */
    @Test
    void ritual_shouldLeadToTheTest() {
        be(Race.KAMAEL, 10);
        play.click(player, KEKROPUS, "32138-02.htm");
        play.click(player, KEKROPUS, "32138-05.htm");
        play.talk(player, KEKROPUS);
        talkTwice(PERWAN);
        assertThat(step()).isEqualTo(2);
        kill(WEREWOLF, 4);
        assertThat(step()).isEqualTo(2);
        kill(WEREWOLF, 2);
        assertThat(step()).isEqualTo(3);
        assertThat(bag.content()).isEqualTo(Map.of(TAIL, 5L));
        assertThat(bag.chanceOf(TAIL)).isEqualTo(0.5);
        talkTwice(PERWAN);
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(4);
        talkTwice(KEKROPUS);
        assertThat(step()).isEqualTo(5);
        play.talk(player, PERWAN);
        clickTwice(PERWAN, "32133-06.html");
        assertThat(step()).isEqualTo(6);
        play.talk(player, PERWAN);
        play.talk(player, KEKROPUS);
        clickTwice(KEKROPUS, "32138-10.html");
        assertThat(step()).isEqualTo(7);
        play.talk(player, KEKROPUS);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32138-02.htm",
                        "32138-05.htm",
                        "32138-06.html",
                        "32133-01.html",
                        "32133-02.html",
                        "32133-03.html",
                        "32133-04.html",
                        "32138-07.html",
                        "32138-08.html",
                        "32133-05.html",
                        "32133-06.html",
                        "32133-07.html",
                        "32138-09.html",
                        "32138-10.html",
                        "32138-11.html");
        verify(casting)
                .cast(
                        any(),
                        eq(player),
                        argThat(skill -> (skill.getSkillId() == 4549) && (skill.getSkillLevel() == 1)));
    }

    @ParameterizedTest(name = "the monster {0}")
    @ValueSource(ints = {22236, 22239, 22240, 22242, 22243, 22245, 22246})
    void claw_shouldComeFromEachOfTheMuertos_upTo10(int muertos) {
        play.startQuest(player, NAME, 7);

        kill(muertos, 9);
        assertThat(step()).isEqualTo(7);
        kill(muertos, 2);

        assertThat(bag.content()).isEqualTo(Map.of(CLAW, 10L));
        assertThat(bag.chanceOf(CLAW)).isEqualTo(1.0);
        assertThat(step()).isEqualTo(8);
    }

    @ParameterizedTest(name = "level {0}: {1} shots")
    @CsvSource({"24, 7000", "25, 0", "30, 0"})
    void kekropus_shouldPayForTheClaws_once(int level, long shots) {
        be(Race.KAMAEL, level);
        play.startQuest(player, NAME, 8);
        bag.with(CLAW, 10);

        play.talk(player, KEKROPUS);
        clickTwice(KEKROPUS, "32138-13.html");
        play.talk(player, KEKROPUS);

        assertThat(play.pagesOf(player)).containsExactly("32138-12.html", "32138-13.html", "alreadycompleted.htm");
        assertThat(bag.count(player, CLAW)).isZero();
        assertThat(bag.count(player, 9720)).isOne();
        assertThat(bag.count(player, 5789)).isEqualTo(shots);
        assertThat(bag.count(player, 1060)).isEqualTo(100);
        assertThat(List.of(4412, 4413, 4414, 4415, 4416))
                .allSatisfy(crystal -> assertThat(bag.count(player, crystal)).isEqualTo(10));
        assertThat(bag.count(player, 57)).isEqualTo(8_799);
        verify(quests).rewardExperience(player, 20_739, 1_777);
        verify(quests).celebrate(player);
        verify(player, shots > 0 ? times(1) : never()).tell(new SoundPlayed("tutorial_voice_026"));
        guide.verify(() -> NewbieGuide.finishErrand(
                player, 100000, NpcStringId.ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @Test
    void sword_shouldNotBeGiven_forNineClaws() {
        play.startQuest(player, NAME, 8);
        bag.with(CLAW, 9);

        play.click(player, KEKROPUS, "32138-13.html");

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
        assertThat(bag.content()).isEqualTo(Map.of(CLAW, 9L));
    }

    @ParameterizedTest(name = "step {0}")
    @CsvSource({
        "3, 9807, 4, 22235, 32133, 32133-02.html, 32133-03.html",
        "8, 9808, 9, 22236, 32138, 32138-11.html, 32138-12.html"
    })
    void lostTrophy_shouldBeWonAgain(
            int step, int trophy, long left, int monster, int npc, String missing, String complete) {
        play.startQuest(player, NAME, step);
        bag.with(trophy, left);

        play.talk(player, npc);
        assertThat(bag.count(player, trophy)).isEqualTo(left);
        play.kill(player, monster);
        play.talk(player, npc);

        assertThat(play.pagesOf(player)).containsExactly(missing, complete);
    }

    @ParameterizedTest(name = "the trophy {2}")
    @CsvSource({"2, 22235, 9807, 5", "7, 22236, 9808, 10"})
    void trophy_shouldGoToThePartyMemberWhoStillNeedsIt(int step, int monster, int trophy, long needed) {
        final Player killer = play.player();
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, player)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
        play.startQuest(killer, NAME, step + 1);
        play.startQuest(player, NAME, step);
        doReturn(needed).when(bag).count(killer, trophy);

        for (int kill = 0; kill < 10; kill++) {
            play.kill(killer, monster);
            bag.takeAll(player, trophy);
        }

        verify(bag, times(10))
                .collect(eq(player), any(), eq(trophy), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
        verify(bag, never())
                .collect(eq(killer), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
    }

    private void be(Race race, int level) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void kill(int monster, int times) {
        for (int kill = 0; kill < times; kill++) {
            play.kill(player, monster);
        }
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
