/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00307_ControlDeviceOfTheGiants;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.ServerValuesFixture;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00307_ControlDeviceOfTheGiantsTest {
    private static final String NAME = "Q00307_ControlDeviceOfTheGiants";
    private static final int DROPH = 32711;
    private static final int HEKATON_PRIME = 25687;
    private static final int SUPPORT_ITEMS = 14850;
    private static final int SHEET_1 = 14851;
    private static final int SHEET_2 = 14852;
    private static final int SHEET_3 = 14853;

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Bag bag = new Bag();
    private final Spawns spawns = mock(Spawns.class);
    private final List<Attackable> called = new ArrayList<>();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        ServerValuesFixture.startEmpty();
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            called.add(play.npc(call.getArgument(0)));
            return called.getLast();
        });
        doAnswer(call -> {
                    when(call.<Npc>getArgument(0).isDecayed()).thenReturn(true);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        play = new ScriptPlay(new Q00307_ControlDeviceOfTheGiants(new Quests(), bag, spawns, ScriptPlay.timers()));
        player = play.player();
        when(player.getLevel()).thenReturn(79);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"78, 32711-02.htm", "79, 32711-01.htm"})
    void droph_shouldTellOfHisDiscovery_fromLevel79(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, DROPH);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "without the sheet {0}")
    @CsvSource({
        "0, 32711-04a.html, 32711-08.html",
        "14851, 32711-04.html, 32711-07.html",
        "14852, 32711-04.html, 32711-07.html",
        "14853, 32711-04.html, 32711-07.html"
    })
    void droph_shouldSeeWhetherAllSheetsAreThere(int missing, String accepted, String reminder) {
        haveTheSheets();
        bag.takeAll(player, missing);

        play.click(player, DROPH, "32711-03.htm");
        play.click(player, DROPH, "32711-04.html");
        play.talk(player, DROPH);

        assertThat(play.pagesOf(player)).containsExactly("32711-03.htm", accepted, reminder);
        assertThat(step(player)).isEqualTo(1);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "32711-05a.html, 186214, 61591, -4152",
        "32711-05b.html, 187554, 60800, -4984",
        "32711-05c.html, 193432, 53922, -4368"
    })
    void droph_shouldShowEachLairOnTheMap(String page, int x, int y, int z) {
        play.startQuest(player, NAME, 1);

        try (MockedStatic<Radar> radar = mockStatic(Radar.class)) {
            play.click(player, DROPH, "32711-05.html");
            play.click(player, DROPH, page);
            play.click(player, DROPH, "32711-06.html");

            radar.verify(() -> Radar.flag(player, x, y, z));
        }
        assertThat(play.pagesOf(player)).containsExactly("32711-05.html", page, "32711-06.html");
    }

    @ParameterizedTest(name = "the raid {0}")
    @CsvSource({"25681, 14851", "25684, 14852", "25680, 14853"})
    void sheet_shouldComeWithEachDeathOfItsRaid(int raid, int sheet) {
        play.startQuest(player, NAME, 1);

        play.kill(player, raid);
        play.kill(player, raid);

        assertThat(bag.content()).isEqualTo(Map.of(sheet, 2L));
        assertThat(bag.chanceOf(sheet)).isEqualTo(1.0);
    }

    @ParameterizedTest(name = "without the sheet {0}")
    @ValueSource(ints = {SHEET_1, SHEET_2, SHEET_3})
    void hekaton_shouldNotCome_withoutAllSheets(int missing) {
        play.startQuest(player, NAME, 1);
        haveTheSheets();
        bag.takeAll(player, missing);

        play.click(player, DROPH, "spawn");

        assertThat(called).isEmpty();
        assertThat(bag.content()).hasSize(2);
        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
    }

    @Test
    void hekaton_shouldBeCalledOnce_forOneOfEachSheet() {
        play.startQuest(player, NAME, 1);
        haveTheSheets();
        haveTheSheets();

        play.click(player, DROPH, "spawn");
        play.click(player, DROPH, "spawn");
        play.talk(player, DROPH);

        verify(spawns, times(1)).spawn(HEKATON_PRIME, new Location(191777, 56197, -7624));
        assertThat(bag.content()).isEqualTo(Map.of(SHEET_1, 1L, SHEET_2, 1L, SHEET_3, 1L));
        assertThat(play.pagesOf(player)).containsExactly("32711-09.html", "32711-09.html", "32711-09.html");
    }

    /** Everybody of the party gets it, nobody is drawn: whoever is far away takes nothing from the one who fights. */
    @ParameterizedTest(name = "the member at {0}, in instance {1}")
    @CsvSource({"0, 0, 2", "50000, 0, 1", "0, 7, 1"})
    void victory_shouldLeadOnTheMembersWhoAreThere(int x, int instance, int step) {
        final Player member = play.player();
        when(member.getX()).thenReturn(x);
        when(member.getInstanceId()).thenReturn(instance);
        formAParty(player, member);
        play.startQuest(player, NAME, 1);
        play.startQuest(member, NAME, 1);

        play.kill(player, HEKATON_PRIME);

        assertThat(step(player)).isEqualTo(2);
        assertThat(step(member)).isEqualTo(step);
    }

    @Test
    void victory_shouldCount_whenAStrangerOfThePartyStrikesLast() {
        final Player stranger = play.player();
        formAParty(stranger, player);
        play.startQuest(player, NAME, 1);

        play.kill(stranger, HEKATON_PRIME);

        assertThat(step(player)).isEqualTo(2);
    }

    @Test
    void victory_shouldPutOffTheNextHekaton_byAnHour() {
        final Player next = play.player();
        formAParty(player, play.player());
        play.startQuest(player, NAME, 1);
        play.startQuest(next, NAME, 1);
        haveTheSheets();
        play.click(player, DROPH, "spawn");
        slay(player, called.getFirst());
        haveTheSheets();

        play.pass(Duration.ofHours(1).minusSeconds(1));
        play.click(next, DROPH, "spawn");
        assertThat(bag.content()).hasSize(3);
        assertThat(called).hasSize(1);
        play.pass(Duration.ofSeconds(1));
        play.click(next, DROPH, "spawn");

        assertThat(play.pagesOf(next)).containsExactly("32711-09a.html", "32711-09.html");
        assertThat(called).hasSize(2);
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void victoryWithoutAParty_shouldCountForNothing() {
        play.startQuest(player, NAME, 1);
        haveTheSheets();
        play.click(player, DROPH, "spawn");

        slay(player, called.getFirst());
        haveTheSheets();
        play.click(player, DROPH, "spawn");

        assertThat(step(player)).isEqualTo(1);
        assertThat(called).hasSize(2);
    }

    @Test
    void hekaton_shouldStayAway_afterARestartToo() {
        WorldLoopExtension.runInPass(() -> ServerValue.named(NAME, "againAt")
                .set(ClockBridge.wallMillis() + Duration.ofMinutes(1).toMillis()));
        play.startQuest(player, NAME, 1);
        haveTheSheets();

        play.click(player, DROPH, "spawn");

        assertThat(called).isEmpty();
        assertThat(bag.content()).hasSize(3);
        assertThat(play.pagesOf(player)).containsExactly("32711-09a.html");
    }

    @Test
    void hekaton_shouldNotComeTwice_whileTheScriptHasNotHeardOfHisDeath() {
        play.startQuest(player, NAME, 1);
        haveTheSheets();
        haveTheSheets();
        play.click(player, DROPH, "spawn");
        when(called.getFirst().isDead()).thenReturn(true);
        when(called.getFirst().isKillUntold()).thenReturn(true);

        play.click(player, DROPH, "spawn");
        passMinutes(10);

        assertThat(called).hasSize(1);
        assertThat(bag.content()).hasSize(3);
        verify(spawns, never()).despawn(any());
    }

    @Test
    void hekaton_shouldLeave_afterTenMinutesWithoutAFight() {
        play.startQuest(player, NAME, 1);
        haveTheSheets();
        play.click(player, DROPH, "spawn");
        final Attackable hekaton = called.getFirst();
        passMinutes(8);
        when(hekaton.isInCombat()).thenReturn(true);
        play.pass(Duration.ofMinutes(1));
        when(hekaton.isInCombat()).thenReturn(false);

        passMinutes(9);
        play.pass(Duration.ofSeconds(59));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(hekaton);
        haveTheSheets();
        play.click(player, DROPH, "spawn");

        assertThat(called).hasSize(2);
    }

    @Test
    void droph_shouldPayOnce_evenWhileAnotherHekatonIsThere_andOfferTheQuestAgain() {
        final Player other = play.player();
        play.startQuest(other, NAME, 1);
        haveTheSheets();
        play.click(other, DROPH, "spawn");
        play.startQuest(player, NAME, 2);

        play.talk(player, DROPH);
        play.talk(player, DROPH);

        assertThat(play.pagesOf(player)).containsExactly("32711-10.html", "32711-01.htm");
        assertThat(bag.content()).isEqualTo(Map.of(SUPPORT_ITEMS, 1L));
    }

    /** One by one: a leap of the clock is one look at whether they fight. */
    private void passMinutes(int minutes) {
        for (int minute = 0; minute < minutes; minute++) {
            play.pass(Duration.ofMinutes(1));
        }
    }

    private void slay(Player killer, Attackable hekaton) {
        when(hekaton.isDead()).thenReturn(true);
        play.kill(killer, hekaton);
    }

    private void haveTheSheets() {
        bag.with(SHEET_1, 1).with(SHEET_2, 1).with(SHEET_3, 1);
    }

    private static void formAParty(Player... members) {
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(members)))
                .when(party)
                .collectMembers(any());
        for (Player member : members) {
            when(member.getParty()).thenReturn(party);
            when(member.isInParty()).thenReturn(true);
        }
    }

    private int step(Player of) {
        return play.stepOf(of, NAME);
    }
}
