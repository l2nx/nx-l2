/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00620_FourGoblets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.PartySettings;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.movement.Movements;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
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
@ResourceLock("GameSettings.PARTY")
class Q00620_FourGobletsTest {
    private static final String NAME = "Q00620_FourGoblets";
    private static final int SPIRIT = 31453;
    private static final int WIGOTH_IN_THE_SEPULCHER = 31452;
    private static final int WIGOTH_IN_THE_TEMPLE = 31454;
    private static final int CHAMBERLAIN = 31919;
    private static final int ADENA = 57;
    private static final int RELIC = 7254;
    private static final int BOX = 7255;
    private static final int ALECTIA = 7256;
    private static final int TISHAS = 7257;
    private static final int MEKARA = 7258;
    private static final int MORIGUL = 7259;
    private static final int KEY = 7260;
    private static final int USED_PASS = 7261;
    private static final int BROOCH = 7262;
    private static final int SHADOW_WITH_ALECTIA = 25339;
    private static final int SHADOW_WITH_MORIGUL = 25349;

    private final Bag bag = spy(new Bag());
    private final Movements movements = mock(Movements.class);
    private final RandomGenerator random = mock(RandomGenerator.class);
    /** What chance draws next; 0 when there is no more. */
    private final Queue<Integer> draws = new ArrayDeque<>();

    private final ChangedSetting<PartySettings> party = ChangedSetting.of(GameSettings.PARTY, "range=1600");
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        when(random.nextInt(anyInt())).thenAnswer(_ -> draws.isEmpty() ? 0 : draws.remove());
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        try {
            play = new ScriptPlay(new Q00620_FourGoblets(new Quests(), bag, movements));
        } catch (RuntimeException | AssertionError e) {
            clock.close();
            throw e;
        }
        player = person(1);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
        party.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"73, 31453-13.htm, 31453-13.htm", "74, 31453-01.htm, 31453-12.htm"})
    void spirit_shouldAskForHelp_fromLevel74(int level, String offer, String answer) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, SPIRIT);
        play.click(player, SPIRIT, "31453-12.htm");

        assertThat(play.pagesOf(player)).containsExactly(offer, answer);
    }

    /** Page by page, each handover twice; at the end the quest can be begun again. */
    @Test
    void goblets_shouldBeCollected_andPaidWithTheBroochOnce() {
        play.talk(player, SPIRIT);
        for (int page = 2; page <= 12; page++) {
            play.click(player, SPIRIT, "31453-%02d.htm".formatted(page));
        }
        play.talk(player, SPIRIT);
        for (int shadow : new int[] {25339, 25342, 25346}) {
            play.kill(player, shadow);
        }
        play.talk(player, WIGOTH_IN_THE_SEPULCHER);
        play.click(player, WIGOTH_IN_THE_SEPULCHER, "31452-04.html");
        play.kill(player, 25349);
        assertHeldAt(1, Map.of(ALECTIA, 1L, TISHAS, 1L, MEKARA, 1L, MORIGUL, 1L));
        play.talk(player, WIGOTH_IN_THE_SEPULCHER);
        play.talk(player, SPIRIT);
        play.click(player, SPIRIT, "31453-27.html");
        play.click(player, SPIRIT, "31453-28.html");
        assertHeldAt(2, Map.of(BROOCH, 1L));
        bag.with(ALECTIA, 1).with(TISHAS, 1).with(MEKARA, 1).with(MORIGUL, 1);
        play.click(player, SPIRIT, "31453-28.html");
        bag.takeAll(player, ALECTIA, TISHAS, MEKARA, MORIGUL);
        play.talk(player, SPIRIT);
        play.talk(player, WIGOTH_IN_THE_SEPULCHER);
        assertHeldAt(2, Map.of(BROOCH, 1L));
        play.click(player, SPIRIT, "31453-15.html");
        play.talk(player, SPIRIT);

        assertThat(bag.content()).isEqualTo(Map.of(BROOCH, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31453-01.htm",
                        "31453-02.htm",
                        "31453-03.htm",
                        "31453-04.htm",
                        "31453-05.htm",
                        "31453-06.htm",
                        "31453-07.htm",
                        "31453-08.htm",
                        "31453-09.htm",
                        "31453-10.htm",
                        "31453-11.htm",
                        "31453-12.htm",
                        "31453-14.html",
                        "31452-03.html",
                        "31452-04.html",
                        "31452-01.html",
                        "31453-26.html",
                        "31453-27.html",
                        "31453-28.html",
                        "31453-29.html",
                        "31452-05.html",
                        "31453-15.html",
                        "31453-01.htm");
    }

    @Test
    void quest_shouldBeginWithTheSpirits_forWhoHasTheBrooch() {
        bag.with(BROOCH, 1);

        play.click(player, SPIRIT, "31453-12.htm");
        play.talk(player, SPIRIT);

        assertHeldAt(2, Map.of(BROOCH, 1L));
        assertThat(play.pagesOf(player)).containsExactly("31453-12.htm", "31453-29.html");
    }

    @ParameterizedTest(name = "without {0}")
    @ValueSource(ints = {ALECTIA, TISHAS, MEKARA, MORIGUL})
    void spirit_shouldAskForEveryGoblet_andAMissingOneIsWonAgain(int missing) {
        startedAt(1);
        for (int goblet : new int[] {ALECTIA, TISHAS, MEKARA, MORIGUL}) {
            if (goblet != missing) {
                bag.with(goblet, 1);
            }
        }
        final Map<Integer, Long> three = bag.content();

        play.talk(player, SPIRIT);
        play.click(player, SPIRIT, "31453-28.html");
        assertHeldAt(1, three);
        for (int shadow : new int[] {25339, 25342, 25346, 25349}) {
            play.kill(player, shadow);
        }
        play.click(player, SPIRIT, "31453-28.html");

        assertHeldAt(2, Map.of(BROOCH, 1L));
        assertThat(play.pagesOf(player)).containsExactly("31453-14.html", "noquest.htm", "31453-28.html");
    }

    @Test
    void spirit_shouldGiveALostBroochAgain_once() {
        startedAt(2);

        play.talk(player, SPIRIT);
        play.talk(player, SPIRIT);

        assertHeldAt(2, Map.of(BROOCH, 1L));
        assertThat(play.pagesOf(player)).containsExactly("31453-29.html", "31453-29.html");
    }

    @ParameterizedTest(name = "at the step {0}")
    @ValueSource(ints = {1, 2})
    void spirit_shouldAnswerEveryQuestion(int step) {
        startedAt(step);
        final List<String> pages = IntStream.rangeClosed(16, 25)
                .mapToObj("31453-%d.html"::formatted)
                .toList();

        pages.forEach(page -> play.click(player, SPIRIT, page));

        assertThat(play.pagesOf(player)).isEqualTo(pages);
    }

    @ParameterizedTest(name = "at the step {0}")
    @ValueSource(ints = {1, 2})
    void stop_shouldTakeTheKeys_andLeaveTheRelics(int step) {
        startedAt(step);
        bag.with(KEY, 2).with(RELIC, 7);

        play.click(player, SPIRIT, "31453-15.html");
        play.click(player, SPIRIT, "31453-15.html");
        play.talk(player, SPIRIT);

        assertThat(bag.content()).isEqualTo(Map.of(RELIC, 7L));
        assertThat(play.pagesOf(player)).containsExactly("31453-15.html", "31453-01.htm");
    }

    /** What a quest names as its items is taken when it ends. */
    @Test
    void end_shouldTakeEveryItemOfTheQuest() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken).containsExactlyInAnyOrder(BOX, ALECTIA, TISHAS, MEKARA, MORIGUL, USED_PASS);
    }

    @ParameterizedTest(name = "the NPC {0}")
    @ValueSource(ints = {31452, 31454, 31919, 31921, 31922, 31923, 31924})
    void npc_shouldHaveNothing_forAStranger(int npc) {
        play.talk(player, npc);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
    }

    @ParameterizedTest(name = "the NPC {0}")
    @CsvSource({
        "31919, 31919-01.html",
        "31921, 31921-01.html",
        "31922, 31922-01.html",
        "31923, 31923-01.html",
        "31924, 31924-01.html"
    })
    void npc_shouldReceiveWhoIsOnTheQuest_atBothSteps(int npc, String page) {
        startedAt(1);
        play.talk(player, npc);
        final Player other = person(2);
        play.startQuest(other, NAME, 2);
        play.talk(other, npc);

        assertThat(play.pagesOf(player)).containsExactly(page);
        assertThat(play.pagesOf(other)).containsExactly(page);
    }

    @ParameterizedTest(name = "the shadow {0}")
    @CsvSource({"25339, 7256", "25342, 7257", "25346, 7258", "25349, 7259"})
    void shadow_shouldGiveItsGoblet_onceAndOnlyWhileTheyAreCollected(int shadow, int goblet) {
        play.kill(player, shadow);
        assertThat(bag.content()).isEmpty();
        startedAt(1);
        play.kill(player, shadow);
        play.kill(player, shadow);
        assertHeldAt(1, Map.of(goblet, 1L));
        bag.takeAll(player, goblet);
        final Player veteran = person(2);
        play.startQuest(veteran, NAME, 2);
        play.kill(veteran, shadow);

        assertThat(bag.content()).isEmpty();
    }

    @Test
    void shadow_shouldGiveItsGoblet_toEveryMemberOnTheQuest() {
        final Player friend = person(2);
        final Player stranger = person(3);
        formAParty(stranger, player, friend);
        startedAt(1);
        play.startQuest(friend, NAME, 1);

        play.kill(stranger, SHADOW_WITH_ALECTIA);

        verifyCollected(player, ALECTIA);
        verifyCollected(friend, ALECTIA);
        verify(bag, never())
                .collect(eq(stranger), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
    }

    @ParameterizedTest(name = "chance {0}")
    @CsvSource({
        "0.9, 18141 18142 18143 18144",
        "0.76, 18145",
        "0.78, 18146",
        "0.73, 18147",
        "0.85, 18148",
        "0.75, 18149",
        "0.58, 18230"
    })
    void monster_shouldHaveABox_withItsChance(double chance, String monsters) {
        startedAt(1);

        for (int monster : idsIn(monsters)) {
            play.kill(player, monster);
            assertThat(bag.chanceOf(BOX)).as("monster %d", monster).isEqualTo(chance);
            assertThat(bag.content()).as("monster %d", monster).isEqualTo(Map.of(BOX, 1L));
            bag.takeAll(player, BOX);
        }
    }

    @ParameterizedTest(name = "{0} or {1}, percent {2}")
    @CsvSource({
        "1, 2, 6, 18137 18169 18172 18191 18226",
        "1, 2, 7, 18134 18167 18170 18188 18223",
        "1, 2, 8, 18166 18195",
        "1, 2, 10, 18122 18125 18128 18131 18168 18175 18178 18181 18184",
        "1, 2, 11, 18171",
        "1, 2, 17, 18173 18176 18179 18182",
        "1, 2, 39, 18139 18193",
        "1, 2, 41, 18138 18140 18192 18194 18229",
        "1, 2, 42, 18133 18135 18136 18187 18189 18190",
        "1, 2, 43, 18222 18225",
        "1, 2, 44, 18121 18124 18127 18130 18224",
        "1, 2, 45, 18174 18177 18180 18183",
        "1, 2, 46, 18185",
        "1, 2, 47, 18186 18220",
        "1, 2, 51, 18120 18123 18126 18129 18221",
        "1, 2, 54, 18132",
        "1, 2, 82, 18227",
        "4, 5, 50, 18212 18213 18214 18215 18216 18217 18218 18219"
    })
    void monster_shouldAlwaysHaveBoxes_andOftenOneMore(long least, long most, int percent, String monsters) {
        startedAt(2);

        for (int monster : idsIn(monsters)) {
            draws.add(percent - 1);
            play.kill(player, monster);
            assertThat(bag.content()).as("monster %d", monster).isEqualTo(Map.of(BOX, most));
            bag.takeAll(player, BOX);
            draws.add(percent);
            play.kill(player, monster);
            assertThat(bag.content()).as("monster %d", monster).isEqualTo(Map.of(BOX, least));
            assertThat(bag.chanceOf(BOX)).isEqualTo(1);
            bag.takeAll(player, BOX);
        }
    }

    @ParameterizedTest(name = "the monster {0}")
    @ValueSource(ints = {18141, 18120, 18212})
    void boxes_shouldGoToAMemberOnTheQuest_neverToAStranger(int monster) {
        final Player stranger = person(2);
        play.kill(stranger, monster);
        assertThat(bag.content()).isEmpty();
        formAParty(stranger, player);
        startedAt(1);

        play.kill(stranger, monster);

        assertThat(bag.content()).containsOnlyKeys(BOX);
        verify(bag, never())
                .collect(eq(stranger), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
    }

    @ParameterizedTest(name = "{0} goblets")
    @CsvSource({"0, 31452-02.html", "2, 31452-02.html", "3, 31452-03.html", "4, 31452-01.html"})
    void wigoth_shouldCountTheGoblets(int goblets, String page) {
        startedAt(1);
        giveGoblets(goblets);

        play.talk(player, WIGOTH_IN_THE_SEPULCHER);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void wigoth_shouldLeadOut_andTakeTheKeys() {
        play.click(player, WIGOTH_IN_THE_SEPULCHER, "EXIT");
        play.click(player, WIGOTH_IN_THE_TEMPLE, "31454-02.html");
        verifyNoInteractions(movements);
        startedAt(1);
        bag.with(KEY, 2);

        play.click(player, WIGOTH_IN_THE_SEPULCHER, "EXIT");
        verify(movements).teleport(player, new Location(169584, -91008, -2912));
        play.click(player, WIGOTH_IN_THE_TEMPLE, "31454-02.html");
        verify(movements).teleport(player, new Location(170000, -88250, -2912));

        assertHeldAt(1, Map.of());
        assertThat(play.pagesOf(player)).containsExactly("31454-02.html");
    }

    /** The first page after the death of a shadow, and the one after it; the next death begins it anew. */
    @ParameterizedTest(name = "{0} goblets, {1} boxes, {2} relics")
    @CsvSource({
        "4, 0, 999, 31454-01.html, 31454-15.html",
        "4, 0, 1000, 31454-03.html, 31454-12.html",
        "4, 1, 999, 31454-06.html, 31454-13.html",
        "4, 1, 1000, 31454-10.html, 31454-14.html",
        "3, 0, 999, 31454-11.html, 31454-15.html",
        "3, 0, 1000, 31454-12.html, 31454-12.html",
        "3, 1, 999, 31454-13.html, 31454-13.html",
        "3, 1, 1000, 31454-14.html, 31454-14.html"
    })
    void wigoth_shouldOfferWhatThePlayerCanDo(int goblets, int boxes, int relics, String first, String second) {
        startedAt(1);
        play.kill(player, SHADOW_WITH_ALECTIA);
        bag.takeAll(player, ALECTIA);
        giveGoblets(goblets);
        bag.with(RELIC, relics);
        if (boxes > 0) {
            bag.with(BOX, boxes);
        }

        play.talk(player, WIGOTH_IN_THE_TEMPLE);
        play.talk(player, WIGOTH_IN_THE_TEMPLE);
        play.kill(player, SHADOW_WITH_MORIGUL);
        play.talk(player, WIGOTH_IN_THE_TEMPLE);

        assertThat(play.pagesOf(player)).containsExactly(first, second, first);
    }

    @ParameterizedTest(name = "at the step {0}")
    @ValueSource(ints = {1, 2})
    void wigoth_shouldDoNothing_beforeAShadowIsDead(int step) {
        startedAt(step);
        bag.with(BROOCH, 1).with(BOX, 1).with(RELIC, 1_000);
        final Map<Integer, Long> held = bag.content();

        play.talk(player, WIGOTH_IN_THE_TEMPLE);
        play.click(player, WIGOTH_IN_THE_TEMPLE, "31454-04.html");
        play.click(player, WIGOTH_IN_THE_TEMPLE, "6881");
        play.click(player, WIGOTH_IN_THE_TEMPLE, "31454-07.html");
        assertHeldAt(step, held);
        play.kill(player, SHADOW_WITH_ALECTIA);
        play.talk(player, WIGOTH_IN_THE_TEMPLE);

        assertThat(play.pagesOf(player))
                .containsExactly("noquest.htm", "noquest.htm", "noquest.htm", "noquest.htm", "31454-14.html");
    }

    /** Who was on the old quest has the step and the goblet, but no word of the shadow. */
    @Test
    void wigoth_shouldBelieveAGoblet() {
        startedAt(1);
        bag.with(MORIGUL, 1).with(BOX, 1);

        play.talk(player, WIGOTH_IN_THE_TEMPLE);
        play.click(player, WIGOTH_IN_THE_TEMPLE, "31454-07.html");

        assertHeldAt(1, Map.of(MORIGUL, 1L, ADENA, 10_000L));
        assertThat(play.pagesOf(player)).containsExactly("31454-13.html", "31454-07.html");
    }

    @ParameterizedTest(name = "the recipe {0}")
    @ValueSource(ints = {6881, 6883, 6885, 6887, 6891, 6893, 6895, 6897, 6899, 7580})
    void wigoth_shouldGiveTheRecipe_forAThousandRelics(int recipe) {
        slewAShadowAt(2);
        bag.with(RELIC, 1_999);

        play.click(player, WIGOTH_IN_THE_TEMPLE, "31454-04.html");
        play.click(player, WIGOTH_IN_THE_TEMPLE, String.valueOf(recipe));
        play.click(player, WIGOTH_IN_THE_TEMPLE, String.valueOf(recipe));
        play.click(player, WIGOTH_IN_THE_TEMPLE, "31454-04.html");

        assertHeldAt(2, Map.of(RELIC, 999L, recipe, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly("31454-04.html", "31454-05.html", "noquest.htm", "noquest.htm");
    }

    @Test
    void wigoth_shouldOpenEveryBox_oneByOne() {
        slewAShadowAt(2);
        bag.with(BOX, 2);

        play.click(player, WIGOTH_IN_THE_TEMPLE, "31454-07.html");
        assertHeldAt(2, Map.of(BOX, 1L, ADENA, 10_000L));
        drawAnEmptyBox();
        play.click(player, WIGOTH_IN_THE_TEMPLE, "31454-07.html");
        play.click(player, WIGOTH_IN_THE_TEMPLE, "31454-07.html");

        assertHeldAt(2, Map.of(ADENA, 10_000L));
        assertThat(play.pagesOf(player)).containsExactly("31454-07.html", "31454-08.html", "noquest.htm");
    }

    @Test
    void chamberlain_shouldBreakEverySecondBox() {
        startedAt(1);
        bag.with(BOX, 3);

        draws.add(49);
        play.click(player, CHAMBERLAIN, "31919-02.html");
        assertHeldAt(1, Map.of(BOX, 2L, ADENA, 10_000L));
        draws.add(50);
        play.click(player, CHAMBERLAIN, "31919-02.html");
        assertHeldAt(1, Map.of(BOX, 1L, ADENA, 10_000L));
        draws.add(49);
        drawAnEmptyBox();
        play.click(player, CHAMBERLAIN, "31919-02.html");
        play.click(player, CHAMBERLAIN, "31919-02.html");

        assertHeldAt(1, Map.of(ADENA, 10_000L));
        assertThat(play.pagesOf(player))
                .containsExactly("31919-02.html", "31919-04.html", "31919-03.html", "31919-05.html");
    }

    /** Both things of one box, as many of each as the table says. */
    @Test
    void box_shouldGiveBothFinds() {
        slewAShadowAt(1);
        bag.takeAll(player, ALECTIA);
        bag.with(BOX, 1);
        draws.addAll(List.of(1, 0, 42, 0, 999));

        play.click(player, WIGOTH_IN_THE_TEMPLE, "31454-07.html");

        assertHeldAt(1, Map.of(1884, 42L, 4048, 1L));
    }

    @ParameterizedTest(name = "the chamberlain {0}: {1}")
    @CsvSource({
        "31919, TELEPORT_TO_4S, 178298, -84574, -7216",
        "31919, TELEPORT_TO_IT, 186942, -75602, -2834",
        "31920, TELEPORT_TO_4S, 178298, -84574, -7216",
        "31920, TELEPORT_TO_IT, 186942, -75602, -2834"
    })
    void teleport_shouldTakeAStranger_forTheBroochOrOnePass(int chamberlain, String link, int x, int y, int z) {
        final Location place = new Location(x, y, z);
        final Player owner = person(2);
        bag.with(USED_PASS, 1);

        play.click(player, chamberlain, link);
        verify(movements).teleport(player, place);
        assertThat(bag.content()).isEmpty();
        play.click(player, chamberlain, link);
        verify(movements).teleport(player, place);
        assertThat(play.pagesOf(player)).containsExactly(chamberlain + "-00.html");
        bag.with(BROOCH, 1).with(USED_PASS, 1);
        play.click(owner, chamberlain, link);

        verify(movements).teleport(owner, place);
        assertThat(bag.content()).isEqualTo(Map.of(BROOCH, 1L, USED_PASS, 1L));
        assertThat(play.pagesOf(owner)).isEmpty();
    }

    /** Of the kind with the scrolls, and neither of them in it. */
    private void drawAnEmptyBox() {
        draws.addAll(List.of(3, 31, 5));
    }

    private void giveGoblets(int count) {
        IntStream.of(MORIGUL, MEKARA, TISHAS, ALECTIA).limit(count).forEach(goblet -> bag.with(goblet, 1));
    }

    private static int[] idsIn(String monsters) {
        return Arrays.stream(monsters.split(" ")).mapToInt(Integer::parseInt).toArray();
    }

    private void verifyCollected(Player member, int goblet) {
        verify(bag).collect(eq(member), any(), eq(goblet), eq(1L), eq(1L), eq(1L), eq(1.0), eq(true));
    }

    private Player person(int id) {
        final Player person = play.player();
        when(person.getObjectId()).thenReturn(id);
        when(person.getLevel()).thenReturn(74);
        return person;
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

    private void slewAShadowAt(int step) {
        startedAt(step);
        play.kill(player, SHADOW_WITH_ALECTIA);
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private void assertHeldAt(int step, Map<Integer, Long> held) {
        assertThat(bag.content()).isEqualTo(held);
        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
    }
}
