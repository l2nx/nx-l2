/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00063_PathOfTheWarder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00063_PathOfTheWarderTest {
    private static final String NAME = "Q00063_PathOfTheWarder";
    private static final int TOBIAS = 30297;
    private static final int BATHIS = 30332;
    private static final int SIONE = 32195;
    private static final int GOBIE = 32198;
    private static final int PATROL = 20053;
    private static final int NOVICE = 20782;
    private static final int LIZARDMAN = 20919;
    private static final int SCOUT = 20920;
    private static final int GUARD = 20921;
    private static final int TAK = 27337;
    private static final int ORDERS = 9762;
    private static final int CHART = 9763;
    private static final int GOBIES_ORDERS = 9764;
    private static final int LETTER_TO_HUMANS = 9765;
    private static final int HUMANS_REPLY = 9766;
    private static final int LETTER_TO_ELVES = 9767;
    private static final int ELVES_REPLY = 9768;
    private static final int REPORT = 9769;
    private static final int CRYSTAL = 9770;
    private static final int SOUL = 9771;
    private static final int EVALUATION = 9772;
    private static final int ADENA = 57;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final List<Attackable> called = new ArrayList<>();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> {
            called.add(play.npc(call.getArgument(0)));
            return called.getLast();
        });
        doAnswer(call -> {
                    when(call.<Npc>getArgument(0).isDecayed()).thenReturn(true);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        play = new ScriptPlay(new Q00063_PathOfTheWarder(quests, bag, spawns, ScriptPlay.timers(), ai));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({
        "MALE_SOLDIER, 18, 32195-04.html",
        "WARDER, 20, 32195-04.html",
        "FEMALE_SOLDIER, 17, 32195-02.html",
        "FEMALE_SOLDIER, 18, 32195-01.htm"
    })
    void sione_shouldAskFemaleSoldiersOfLevel18(PlayerClass type, int level, String page) {
        when(player.getPlayerClass()).thenReturn(type);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, SIONE);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    /** Each link that gives or takes twice: the second time nothing happens. */
    @Test
    void errands_shouldLeadToTheHuntForTak() {
        startedAt(1);

        play.click(player, SIONE, "32195-06.html");
        clickTwice(SIONE, "32195-08.html");
        kill(NOVICE, 11);
        kill(PATROL, 4);
        assertThat(bag.content()).isEqualTo(Map.of(ORDERS, 10L, CHART, 4L));
        assertThat(step()).isEqualTo(2);
        play.talk(player, SIONE);
        kill(PATROL, 2);
        assertThat(bag.content()).isEqualTo(Map.of(ORDERS, 10L, CHART, 5L));
        assertThat(step()).isEqualTo(3);
        talkTwice(SIONE);
        assertHeldAt(4, GOBIES_ORDERS);
        clickTwice(GOBIE, "32198-03.html");
        assertHeldAt(5, LETTER_TO_HUMANS);
        clickTwice(BATHIS, "30332-03.html");
        assertHeldAt(5, HUMANS_REPLY);
        play.click(player, BATHIS, "30332-05.html");
        clickTwice(BATHIS, "30332-06.html");
        assertThat(step()).isEqualTo(6);
        talkTwice(GOBIE);
        assertThat(bag.content()).isEmpty();
        play.click(player, GOBIE, "32198-07.html");
        clickTwice(GOBIE, "32198-08.html");
        assertHeldAt(7, LETTER_TO_ELVES);
        talkTwice(TOBIAS);
        assertThat(bag.content()).isEmpty();
        play.click(player, TOBIAS, "30297-03.html");
        play.click(player, TOBIAS, "30297-04.html");
        clickTwice(TOBIAS, "30297-06.html");
        assertHeldAt(8, ELVES_REPLY);
        play.talk(player, GOBIE);
        assertThat(bag.content()).isEmpty();
        clickTwice(GOBIE, "32198-12.html");
        assertHeldAt(9, REPORT);
        talkTwice(SIONE);
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(10);
        play.talk(player, GOBIE);
        play.click(player, GOBIE, "32198-15.html");
        clickTwice(GOBIE, "32198-16.html");
        assertHeldAt(11, CRYSTAL);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32195-06.html",
                        "32195-08.html",
                        "32195-09.html",
                        "32195-10.html",
                        "32195-11.html",
                        "32198-03.html",
                        "30332-03.html",
                        "noquest.htm",
                        "30332-05.html",
                        "30332-06.html",
                        "32198-05.html",
                        "32198-06.html",
                        "32198-07.html",
                        "32198-08.html",
                        "30297-01.html",
                        "30297-02.html",
                        "30297-03.html",
                        "30297-04.html",
                        "30297-06.html",
                        "32198-10.html",
                        "32198-12.html",
                        "32195-13.html",
                        "32195-12.html",
                        "32198-14.html",
                        "32198-15.html",
                        "32198-16.html");
    }

    /** Who has closed the window before the last link gets the thing with the next talk. */
    @Test
    void closedWindow_shouldNotCostTheReplyTheReportOrTheCrystal() {
        startedAt(7);
        play.talk(player, TOBIAS);
        play.click(player, TOBIAS, "30297-04.html");
        talkTwice(TOBIAS);
        assertHeldAt(8, ELVES_REPLY);
        play.talk(player, GOBIE);
        talkTwice(GOBIE);
        assertHeldAt(9, REPORT);
        play.talk(player, SIONE);
        play.click(player, GOBIE, "32198-15.html");
        talkTwice(GOBIE);
        assertHeldAt(11, CRYSTAL);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30297-01.html",
                        "30297-04.html",
                        "30297-05.html",
                        "30297-07.html",
                        "32198-10.html",
                        "32198-11.html",
                        "32198-13.html",
                        "32195-13.html",
                        "32198-15.html",
                        "32198-17.html",
                        "32198-18.html");
    }

    @ParameterizedTest(name = "at step {0} the NPC {1}: {2}")
    @CsvSource({
        "5, 30332, 30332-05.html",
        "5, 30332, 30332-06.html",
        "6, 32198, 32198-07.html",
        "6, 32198, 32198-08.html",
        "7, 30297, 30297-03.html",
        "7, 30297, 30297-04.html",
        "7, 30297, 30297-06.html",
        "8, 32198, 32198-12.html",
        "10, 32198, 32198-16.html"
    })
    void link_shouldWait_untilThePageBeforeWasShown(int step, int npc, String link) {
        startedAt(step);

        play.click(player, npc, link);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(step);
    }

    @ParameterizedTest(name = "at step {0} the NPC {1} gives {2}")
    @CsvSource({
        "4, 32195, 9764",
        "5, 32198, 9765",
        "6, 30332, 9766",
        "7, 32198, 9767",
        "8, 30297, 9768",
        "9, 32198, 9769",
        "11, 32198, 9770"
    })
    void lostPaper_shouldBeGivenAgainOnce(int step, int npc, int item) {
        startedAt(step);

        talkTwice(npc);

        assertHeldAt(step, item);
    }

    @Test
    void lostReplyOfTheHumans_shouldBeGivenAgain_beforeThePlayerLeavesBathis() {
        startedAt(5);
        play.talk(player, BATHIS);
        assertThat(bag.content()).isEmpty();
        play.click(player, BATHIS, "30332-03.html");
        bag.takeAll(player, HUMANS_REPLY);

        talkTwice(BATHIS);

        assertHeldAt(5, HUMANS_REPLY);
        assertThat(play.pagesOf(player))
                .containsExactly("30332-01.html", "30332-03.html", "30332-04.html", "30332-04.html");
    }

    @Test
    void tak_shouldComeWithTheFifthLizardman_andAttackThePlayer() {
        startedAt(11);
        bag.with(CRYSTAL, 1);

        kill(LIZARDMAN, 2);
        kill(SCOUT, 1);
        kill(GUARD, 1);
        assertThat(called).isEmpty();
        play.kill(player, LIZARDMAN);
        assertThat(called).extracting(Npc::getId).containsExactly(TAK);
        verify(ai).attack(called.getFirst(), player);
        play.kill(player, called.getFirst());
        play.kill(player, called.getFirst());
        kill(LIZARDMAN, 5);

        assertHeldAt(12, SOUL);
        assertThat(called).hasSize(1);
    }

    @Test
    void gobie_shouldLetTheLizardmenBeCountedAnew() {
        startedAt(11);
        kill(LIZARDMAN, 4);

        play.talk(player, GOBIE);
        kill(LIZARDMAN, 4);
        assertThat(called).isEmpty();
        play.kill(player, LIZARDMAN);

        assertThat(called).hasSize(1);
    }

    @Test
    void tak_shouldLeaveAfterTenMinutes_andComeAgain() {
        startedAt(11);
        kill(LIZARDMAN, 5);

        play.pass(Duration.ofMinutes(10).minusSeconds(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(called.getFirst());
        kill(LIZARDMAN, 5);
        play.kill(player, called.getLast());

        assertThat(called).hasSize(2);
        assertHeldAt(12, SOUL);
    }

    @Test
    void tak_shouldBeCaptured_whenHeDiesInHisLastSeconds() {
        startedAt(11);
        kill(LIZARDMAN, 5);
        when(called.getFirst().isDead()).thenReturn(true);

        play.pass(Duration.ofMinutes(10));
        verify(spawns, never()).despawn(any());
        play.kill(player, called.getFirst());

        assertHeldAt(12, SOUL);
    }

    @Test
    void tak_shouldBelongToWhoHasDrawnHimOut_whoeverOfThePartyKills() {
        startedAt(11);
        final Player other = player(12);
        play.startQuest(other, NAME, 11);
        kill(LIZARDMAN, 5);

        play.kill(other, called.getFirst());
        assertThat(bag.content()).isEmpty();
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(other, player)))
                .when(party)
                .collectMembers(any());
        when(other.getParty()).thenReturn(party);
        play.kill(other, called.getFirst());

        assertHeldAt(12, SOUL);
        assertThat(play.stepOf(other, NAME)).isEqualTo(11);
    }

    @Test
    void lostSoul_shouldBeCapturedAgain() {
        startedAt(12);

        play.talk(player, GOBIE);
        kill(LIZARDMAN, 5);
        play.kill(player, called.getFirst());

        assertThat(play.pagesOf(player)).containsExactly("32198-18.html");
        assertHeldAt(12, SOUL);
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"18, 591724, 35442", "19, 456128, 28744", "20, 320534, 22046", "21, 320534, 22046"})
    void gobie_shouldPayOnce_theHigherTheLevelTheLess(int level, long experience, int sp) {
        when(player.getLevel()).thenReturn(level);
        startedAt(12);
        bag.with(SOUL, 1);

        play.talk(player, GOBIE);
        // The end of the quest takes its items, which the bag of the test does not know.
        bag.takeAll(player, SOUL);
        play.talk(player, GOBIE);
        play.talk(player, SIONE);

        verify(quests).rewardExperience(player, experience, sp);
        assertThat(bag.content()).isEqualTo(Map.of(EVALUATION, 1L, ADENA, 163_800L));
        assertThat(play.pagesOf(player)).containsExactly("32198-19.html", "32198-20.html", "32195-03.html");
    }

    private void assertHeldAt(int step, int item) {
        assertThat(bag.content()).isEqualTo(Map.of(item, 1L));
        assertThat(step()).isEqualTo(step);
    }

    private Player player(int handle) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        return made;
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private void kill(int monster, int times) {
        for (int kill = 0; kill < times; kill++) {
            play.kill(player, monster);
        }
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
