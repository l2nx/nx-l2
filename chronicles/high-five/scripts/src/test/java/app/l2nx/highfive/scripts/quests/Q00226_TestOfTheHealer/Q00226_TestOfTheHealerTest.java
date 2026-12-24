/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00226_TestOfTheHealer;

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

import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Attackable;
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
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00226_TestOfTheHealerTest {
    private static final String NAME = "Q00226_TestOfTheHealer";
    private static final int SORIUS = 30327;
    private static final int ALLANA = 30424;
    private static final int PERRIN = 30428;
    private static final int BANDELLOS = 30473;
    private static final int GUPU = 30658;
    private static final int WINDY = 30660;
    private static final int DARK_ELF = 30661;
    private static final int KRISTINA = 30665;
    private static final int DAURIN = 30674;
    private static final int AGENT = 27122;
    private static final int LEADER = 27123;
    private static final int TATOMA = 27134;
    private static final int REPORT = 2810;
    private static final int KRISTINAS_LETTER = 2811;
    private static final int PICTURE = 2812;
    private static final int STATUE = 2813;
    private static final int PEBBLES = 2814;
    private static final int ORDER = 2815;
    private static final int LETTER_1 = 2816;
    private static final int MARK = 2820;
    private static final int DIAMOND = 7562;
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
            final Attackable npc = play.npc(call.getArgument(0));
            called.add(npc);
            return npc;
        });
        play = new ScriptPlay(new Q00226_TestOfTheHealer(quests, bag, spawns, ai, ScriptPlay.timers()));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "white magic {0}, level {1}")
    @CsvSource({"false, 39, 30473-02.html", "true, 38, 30473-01.html", "true, 39, 30473-03.htm"})
    void bandellos_shouldAskForAHealerOfLevel39(boolean whiteMagic, int level, String page) {
        be(PlayerClass.CLERIC, whiteMagic, level);

        play.talk(player, BANDELLOS);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"CLERIC, 60", "KNIGHT, 104", "ORACLE, 45", "ELVEN_KNIGHT, 72", "PALADIN, 72"})
    void yes_shouldGiveTheReportAndTheDiamondsOfTheClass(PlayerClass playerClass, long diamonds) {
        be(playerClass, true, 39);

        clickTwice(BANDELLOS, "ACCEPT");

        assertThat(bag.content()).isEqualTo(Map.of(REPORT, 1L, DIAMOND, diamonds));
        assertThat(play.pagesOf(player)).containsExactly("30473-04a.htm");
    }

    @Test
    void perrin_shouldTellTheTruth_onceTatomaIsDead() {
        startedAt(1);
        bag.with(REPORT, 1);
        final Attackable perrin = play.npc(PERRIN);

        play.click(player, perrin, "30428-02.html");
        play.click(player, perrin, "30428-02.html");
        assertThat(called).extracting(Attackable::getId).containsExactly(TATOMA);
        verify(ai).attack(called.getFirst(), player);
        when(called.getFirst().isDecayed()).thenReturn(true);
        play.talk(player, perrin);
        play.click(player, perrin, "30428-02.html");
        assertThat(called).hasSize(2);
        assertThat(step()).isEqualTo(2);
        die(called.get(1));
        assertThat(step()).isEqualTo(3);
        play.talk(player, perrin);
        play.talk(player, perrin);
        talkTwice(ALLANA);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30428-02.html",
                        "30428-02.html",
                        "30428-01.html",
                        "30428-02.html",
                        "30428-03.html",
                        "30428-04.html",
                        "30424-01.html",
                        "30424-02.html");
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(5);
    }

    @Test
    void enemy_shouldBelongToWhoHasCalledIt_whoeverOfThePartyKills() {
        startedAt(1);
        play.click(player, PERRIN, "30428-02.html");
        final Player other = player(12);
        play.startQuest(other, NAME, 2);

        play.kill(other, called.getFirst());
        assertThat(play.stepOf(other, NAME)).isEqualTo(2);
        assertThat(step()).isEqualTo(2);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(other, player)))
                .when(party)
                .collectMembers(any());
        when(other.getParty()).thenReturn(party);
        play.kill(other, called.getFirst());

        assertThat(play.stepOf(other, NAME)).isEqualTo(2);
        assertThat(step()).isEqualTo(3);
    }

    @Test
    void enemies_shouldLeaveAfter200Seconds_butADeadOneStillCounts() {
        startedAt(10);
        play.click(player, DAURIN, "30674-02.html");
        assertThat(called).extracting(Attackable::getId).containsExactly(AGENT, AGENT, LEADER);
        final Attackable leader = called.getLast();
        when(leader.isDead()).thenReturn(true);

        play.pass(Duration.ofSeconds(199));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(called.get(0));
        verify(spawns).despawn(called.get(1));
        verify(spawns, never()).despawn(leader);
        play.kill(player, leader);

        assertThat(bag.content()).isEqualTo(Map.of(LETTER_1, 1L));
        assertThat(step()).isEqualTo(12);
    }

    /** Every handover twice: the second time gives nothing. */
    @Test
    void donation_shouldLeadToWindyAndTheStatue() {
        startedAt(5);
        bag.with(ADENA, 199_999);

        talkTwice(GUPU);
        clickTwice(GUPU, "30658-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 99_999L, PICTURE, 1L));
        play.talk(player, GUPU);
        final Attackable windy = play.npc(WINDY);
        play.talk(player, windy);
        play.click(player, windy, "30660-03.html");
        play.click(player, windy, "30660-03.html");
        verify(spawns).despawn(windy);
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 99_999L, PEBBLES, 1L));
        play.talk(player, WINDY);
        assertThat(step()).isEqualTo(8);
        talkTwice(GUPU);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30658-01.html",
                        "30658-01.html",
                        "30658-02.html",
                        "30658-04.html",
                        "30660-01.html",
                        "30660-03.html",
                        "30660-04.html",
                        "30658-06.html",
                        "30658-07.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 99_999L, STATUE, 1L));
        assertThat(step()).isEqualTo(9);
    }

    @Test
    void donation_shouldCostTheWholeSum() {
        startedAt(6);
        bag.with(ADENA, 99_999);

        play.click(player, GUPU, "30658-02.html");

        assertThat(play.pagesOf(player)).containsExactly("30658-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 99_999L));
        assertThat(step()).isEqualTo(6);
    }

    @Test
    void refusal_shouldLeadToSorius_withoutADonation() {
        startedAt(6);
        bag.with(ADENA, 100_000);

        play.click(player, GUPU, "30658-03.html");
        play.click(player, GUPU, "30658-02.html");
        play.talk(player, GUPU);
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 100_000L));
        talkTwice(SORIUS);

        assertThat(play.pagesOf(player))
                .containsExactly("30658-03.html", "30658-07.html", "30327-01.html", "30327-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 100_000L, ORDER, 1L));
        assertThat(step()).isEqualTo(10);
    }

    @Test
    void daurin_shouldCallTheLeaderAgain_onceTheFirstIsGone() {
        startedAt(10);
        bag.with(ORDER, 1);
        final Attackable daurin = play.npc(DAURIN);
        play.click(player, daurin, "30674-02.html");
        play.click(player, daurin, "30674-02.html");
        assertThat(bag.content()).isEmpty();

        play.talk(player, daurin);
        assertThat(called).hasSize(3);
        when(called.getLast().isDecayed()).thenReturn(true);
        play.talk(player, daurin);
        assertThat(called).extracting(Attackable::getId).containsExactly(AGENT, AGENT, LEADER, AGENT, LEADER);
        die(called.get(3));
        assertThat(bag.content()).isEmpty();
        die(called.getLast());
        play.kill(player, called.getLast());
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_1, 1L));
        play.talk(player, daurin);
        play.talk(player, daurin);

        assertThat(play.pagesOf(player))
                .containsExactly("30674-02.html", "30674-02a.html", "30674-02a.html", "30674-03.html", "30674-04.html");
        assertThat(step()).isEqualTo(13);
    }

    @Test
    void letter_shouldGoToWhoHasCalledTheLeader_only() {
        startedAt(12);
        play.talk(player, DAURIN);
        final Player other = player(12);
        play.startQuest(other, NAME, 12);

        play.kill(other, called.getLast());
        assertThat(bag.content()).isEmpty();
        die(called.getLast());

        assertThat(bag.content()).isEqualTo(Map.of(LETTER_1, 1L));
    }

    @Test
    void lostFirstLetter_shouldBeWonAgain() {
        startedAt(12);

        play.talk(player, DAURIN);
        die(called.getLast());

        assertThat(play.pagesOf(player)).containsExactly("30674-02a.html");
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_1, 1L));
        assertThat(step()).isEqualTo(12);
    }

    @ParameterizedTest(name = "at step {0} the soldier {2} carries the letter")
    @CsvSource({
        "13, 27124, 27124, 14, 2817, 15, 30661-01.html",
        "14, 27124, 27124, 14, 2817, 15, 30661-01.html",
        "15, 27125, 27125, 16, 2818, 17, 30661-02.html",
        "16, 27125, 27125, 16, 2818, 17, 30661-02.html",
        "17, 27126, 27127, 18, 2819, 19, 30661-03.html",
        "18, 27126, 27127, 18, 2819, 19, 30661-03.html"
    })
    void darkElf_shouldLeaveThreeSoldiersBehind(
            int step, int companion, int carrier, int fight, int letter, int next, String page) {
        startedAt(step);
        final Attackable elf = play.npc(DARK_ELF);

        play.talk(player, elf);
        verify(spawns).despawn(elf);
        assertThat(called).extracting(Attackable::getId).containsExactly(companion, companion, carrier);
        assertThat(step()).isEqualTo(fight);
        die(called.getLast());
        play.kill(player, called.getLast());

        assertThat(bag.content()).isEqualTo(Map.of(letter, 1L));
        assertThat(step()).isEqualTo(next);
        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void wizard_shouldCarryNoLetter() {
        startedAt(17);
        play.talk(player, DARK_ELF);

        die(called.getFirst());

        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(18);
    }

    @ParameterizedTest(name = "the scout {0}")
    @ValueSource(ints = {30662, 30663, 30664})
    void scouts_shouldFollowTheChase_andFindTheSaint(int scout) {
        for (int step = 13; step <= 21; step++) {
            final Player other = player(100 + step);
            play.startQuest(other, NAME, step);
            play.talk(other, scout);
            final String number = step < 15 ? "-01" : step < 19 ? "-02" : "-03";
            assertThat(play.pagesOf(other)).as("step " + step).containsExactly(scout + number + ".html");
            assertThat(play.stepOf(other, NAME)).isEqualTo(step < 19 ? step : 21);
        }
    }

    @Test
    void darkElf_shouldNotSendBack_whoKnowsWhereTheSaintIs() {
        startedAt(19);

        talkTwice(DARK_ELF);
        assertThat(step()).isEqualTo(20);
        play.talk(player, 30662);
        play.talk(player, DARK_ELF);

        assertThat(step()).isEqualTo(21);
        assertThat(called).isEmpty();
    }

    /** Every handover twice: the second time gives nothing. */
    @Test
    void saint_shouldSendToSorius_andThePayComesOnce() {
        startedAt(21);
        bag.with(2816, 1).with(2817, 1).with(2818, 1).with(2819, 1);

        play.talk(player, KRISTINA);
        clickTwice(KRISTINA, "30665-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(KRISTINAS_LETTER, 1L));
        play.talk(player, KRISTINA);
        talkTwice(SORIUS);
        assertThat(bag.content()).isEmpty();
        play.click(player, BANDELLOS, "30473-09.html");
        assertThat(bag.content()).isEmpty();
        talkTwice(BANDELLOS);

        assertThat(play.pagesOf(player).subList(0, 7))
                .containsExactly(
                        "30665-01.html",
                        "30665-02.html",
                        "30665-04.html",
                        "30327-03.html",
                        "30327-04.html",
                        "noquest.htm",
                        "30473-06.html");
        assertThat(bag.content()).isEqualTo(Map.of(MARK, 1L, ADENA, 266_980L));
        verify(quests).rewardExperience(player, 1_476_566, 101_324);
    }

    @Test
    void statue_shouldBeReturnedToTheShrine() {
        startedAt(23);
        bag.with(STATUE, 1);

        play.talk(player, BANDELLOS);
        play.click(player, BANDELLOS, "30473-08.html");
        assertThat(bag.content()).isEqualTo(Map.of(STATUE, 1L));
        clickTwice(BANDELLOS, "30473-09.html");

        assertThat(play.pagesOf(player)).containsExactly("30473-07.html", "30473-08.html", "30473-09.html");
        assertThat(bag.content()).isEqualTo(Map.of(STATUE, 1L, MARK, 1L, ADENA, 233_490L));
        verify(quests).rewardExperience(player, 738_283, 50_662);
    }

    private void die(Attackable npc) {
        when(npc.isDead()).thenReturn(true);
        play.kill(player, npc);
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private void be(PlayerClass playerClass, boolean whiteMagic, int level) {
        when(player.getPlayerClass()).thenReturn(playerClass);
        when(player.isInCategory(CategoryType.WHITE_MAGIC_GROUP)).thenReturn(whiteMagic);
        when(player.getLevel()).thenReturn(level);
    }

    private Player player(int handle) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        return made;
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
