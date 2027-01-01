/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.OracleTeleport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.data.xml.TeleporterData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.sevensigns.SevenSignsDungeon;
import app.l2nx.highfive.world.movement.Movements;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class OracleTeleportTest {
    private static final int PRIEST_OF_DAWN = 31078;
    private static final int FESTIVAL_GUIDE = 31127;
    private static final int RIFT_POST = 31488;
    private static final int GATE_KEEPER = 31494;
    private static final int ZIGGURAT = 31095;

    private static final String LINK_OF_THE_GATE_KEEPERS = "5.htm";
    private static final String LINK_OF_THE_ZIGGURATS = "zigurratDimensional";
    private static final int DIMENSIONAL_FRAGMENT = 7079;
    private static final SoundPlayed ACCEPTED = new SoundPlayed("ItemSound.quest_accept");

    private static final Location ORACLE_OF_DAWN = new Location(-80157, 111344, -4901);
    private static final Location ORACLE_OF_DUSK = new Location(-81261, 86531, -5157);
    private static final Location RIFT = new Location(-114755, -179466, -6752);
    private static final Location HOME_OF_THE_PRIEST = new Location(-80555, 150337, -3040);

    private final Items items = mock(Items.class);
    private final Movements movements = mock(Movements.class);
    private final SevenSigns sevenSigns = mock(SevenSigns.class);
    private MockedStatic<QuestLog> questLog;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void aPlayerWhomEverybodyLetsPass() {
        questLog = mockStatic(QuestLog.class);
        play = new ScriptPlay(new OracleTeleport(items, movements, sevenSigns));
        player = play.player();
        be(85, 0, true);
        when(sevenSigns.getPlayerCabal(player.getObjectId())).thenReturn(SevenSigns.CABAL_DAWN);
        when(player.getAdena()).thenReturn(24_500L);
        when(items.take(eq(player), anyInt(), anyLong())).thenReturn(true);
    }

    @AfterEach
    void close() {
        play.close();
        questLog.close();
    }

    @Nested
    class Return {
        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.scripts.ai.others.OracleTeleport.OracleTeleportTest#waysIn")
        void post_shouldSendBackOnce_whereThePlayerCameFrom(int npcId, String link, Location home) {
            comeThrough(npcId, link);
            verify(movements, never()).teleport(player, home, 0);

            play.click(player, RIFT_POST, "Return");

            verify(movements).teleport(player, home, 0);
            assertThat(play.pagesOf(player)).endsWith("rift_back.htm");
            assertNobodyIsRemembered();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.scripts.ai.others.OracleTeleport.OracleTeleportTest#waysIn")
        void return_shouldSetInsideByThePlace(int npcId, String link, Location home, boolean inside) {
            for (int wayBack : new int[] {RIFT_POST, FESTIVAL_GUIDE}) {
                for (boolean before : new boolean[] {true, false}) {
                    comeThrough(npcId, link);
                    setInside(before);

                    play.click(player, wayBack, "Return");

                    assertThat(isInside())
                            .as("back to %s by %d, inside before: %s", home, wayBack, before)
                            .isEqualTo(inside);
                }
            }
        }

        @ParameterizedTest
        @ValueSource(ints = {31488, 31489, 31490, 31491, 31492, 31493})
        void post_shouldSendBackToTheTown_whereThePlayerIsOutside(int post) {
            play.talk(player, PRIEST_OF_DAWN);

            play.click(player, post, "Return");

            verify(movements).teleport(player, HOME_OF_THE_PRIEST, 0);
            assertThat(play.pagesOf(player)).containsExactly("rift_back.htm");
            assertThat(isInside()).isFalse();
        }

        @ParameterizedTest
        @ValueSource(ints = {31127, 31128, 31129, 31130, 31131, 31137, 31138, 31139, 31140, 31141})
        void guide_shouldSendBackOnce_withoutAPage(int guide) {
            play.talk(player, PRIEST_OF_DAWN);

            play.click(player, guide, "Return");

            verify(movements).teleport(player, HOME_OF_THE_PRIEST, 0);
            assertThat(play.pagesOf(player)).isEmpty();
            assertThat(isInside()).isFalse();
            assertNobodyIsRemembered();
        }

        @ParameterizedTest
        @CsvSource({FESTIVAL_GUIDE + ", true", FESTIVAL_GUIDE + ", false", RIFT_POST + ", true", RIFT_POST + ", false"})
        void unknownPlayer_shouldBeSentToEachPlaceOutsideAlike(int npcId, boolean before) {
            final RandomGenerator dice = new RandomGenerator() {
                private int roll;

                @Override
                public long nextLong() {
                    return 0;
                }

                @Override
                public int nextInt(int bound) {
                    return roll++ % bound;
                }
            };

            try (FixedClockBinding _ = FixedClockBinding.bind(
                    new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice)) {
                placesOutside().forEach(_ -> {
                    setInside(before);
                    play.click(player, npcId, "Return");
                    assertThat(isInside()).isFalse();
                });
            }

            final ArgumentCaptor<Location> places = ArgumentCaptor.forClass(Location.class);
            verify(movements, times(36)).teleport(eq(player), places.capture(), eq(0));
            assertThat(places.getAllValues()).containsExactlyInAnyOrderElementsOf(placesOutside());
            assertThat(play.pagesOf(player)).hasSize(36).containsOnly("rift_back_unknown.htm");
        }

        @ParameterizedTest
        @ValueSource(ints = {RIFT_POST, FESTIVAL_GUIDE})
        void return_shouldLeadToAPlaceOutside_whenTheGateOfTheDungeonRefusesThePlayer(int wayBack) {
            play.click(player, GATE_KEEPER, LINK_OF_THE_GATE_KEEPERS);
            clearInvocations(movements, player);
            when(sevenSigns.getPlayerCabal(player.getObjectId())).thenReturn(SevenSigns.CABAL_NULL);

            play.click(player, wayBack, "Return");

            final ArgumentCaptor<Location> place = ArgumentCaptor.forClass(Location.class);
            verify(movements).teleport(eq(player), place.capture(), eq(0));
            assertThat(placesOutside()).contains(place.getValue());
            assertThat(isInside()).isFalse();
            assertThat(play.pagesOf(player)).containsExactly("rift_back_unknown.htm");
            assertNobodyIsRemembered();
        }

        @ParameterizedTest(name = "the seals are judged: {0}")
        @ValueSource(booleans = {true, false})
        void return_shouldLeadInside_whomTheGateLetsIn_thoughALoginWouldNot(boolean validation) {
            when(sevenSigns.refusalOfTheDungeon(player)).thenReturn(ServerText.SENT_TO_TOWN_BY_SEAL_VALIDATION);
            when(sevenSigns.isSealValidationPeriod()).thenReturn(validation);
            when(sevenSigns.isCompResultsPeriod()).thenReturn(!validation);
            when(sevenSigns.getCabalHighestScore()).thenReturn(SevenSigns.CABAL_NULL);
            play.click(player, GATE_KEEPER, LINK_OF_THE_GATE_KEEPERS);

            play.click(player, RIFT_POST, "Return");

            assertThat(play.pagesOf(player)).endsWith("rift_back.htm");
            assertThat(isInside()).isTrue();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.scripts.ai.others.OracleTeleport.OracleTeleportTest#waysInside")
        void return_shouldAskForTheSealOfTheDungeonThePlaceLiesIn(int npcId, String link, Location home) {
            when(sevenSigns.isSealValidationPeriod()).thenReturn(true);
            when(sevenSigns.getCabalHighestScore()).thenReturn(SevenSigns.CABAL_DAWN);

            for (int seal : new int[] {SevenSigns.SEAL_AVARICE, SevenSigns.SEAL_GNOSIS}) {
                when(sevenSigns.getSealOwner(anyInt())).thenReturn(SevenSigns.CABAL_DUSK);
                when(sevenSigns.getSealOwner(seal)).thenReturn(SevenSigns.CABAL_DAWN);
                comeThrough(npcId, link);

                play.click(player, RIFT_POST, "Return");

                assertThat(isInside())
                        .as("back to %s with the seal %d", home, seal)
                        .isEqualTo(seal == sealOfTheDungeonAt(home));
            }
        }

        /** The gate that leads next to the place tells by the link of its page what the dungeon is. */
        private static int sealOfTheDungeonAt(Location place) {
            final int gate = waysIn().filter(
                            way -> LINK_OF_THE_ZIGGURATS.equals(way.get()[1]) && !(Boolean) way.get()[3])
                    .map(way -> (Integer) way.get()[0])
                    .min(Comparator.comparingDouble(ziggurat -> distance(placeBehind(ziggurat), place)))
                    .orElseThrow();
            assertThat(distance(placeBehind(gate), place)).isLessThan(1_000);
            final String page = pageOf(gate);
            assertThat(page).containsPattern("_(necro|cata) 0\"");
            return page.contains("_necro 0") ? SevenSigns.SEAL_AVARICE : SevenSigns.SEAL_GNOSIS;
        }

        private static ILocational placeBehind(int gate) {
            return TeleporterData.getInstance().getHolder(gate, "OTHER").getLocation(0);
        }

        private static double distance(ILocational one, ILocational other) {
            return Math.hypot(one.getX() - other.getX(), one.getY() - other.getY());
        }

        private static String pageOf(int gate) {
            try {
                return Files.readString(Path.of("data/html/teleporter/" + gate + ".htm"));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Test
        void return_shouldNotAskTheGate_whenThePlayerCameFromOutside() {
            when(sevenSigns.getPlayerCabal(player.getObjectId())).thenReturn(SevenSigns.CABAL_NULL);
            play.talk(player, PRIEST_OF_DAWN);

            play.click(player, RIFT_POST, "Return");

            verify(movements).teleport(player, HOME_OF_THE_PRIEST, 0);
        }

        private static List<Location> placesOutside() {
            return waysIn().map(Arguments::get)
                    .filter(way -> !(Boolean) way[3])
                    .map(way -> (Location) way[2])
                    .toList();
        }
    }

    @Nested
    class Oracles {
        @ParameterizedTest
        @MethodSource("app.l2nx.highfive.scripts.ai.others.OracleTeleport.OracleTeleportTest#priests")
        void priest_shouldLeadToItsOracle(int priest, Location oracle) {
            play.talk(player, priest);

            assertLedTo(oracle);
            verify(player).tell(ACCEPTED);
        }

        @ParameterizedTest
        @MethodSource("app.l2nx.highfive.scripts.ai.others.OracleTeleport.OracleTeleportTest#priests")
        void festival_shouldLeadToTheOracleOfTheRememberedPriest(int priest, Location oracle) {
            play.talk(player, priest);
            clearInvocations(movements, player);
            setInside(false);

            play.click(player, RIFT_POST, "Festival");

            assertLedTo(oracle);
            verify(player, never()).tell(ACCEPTED);
        }

        private void assertLedTo(Location oracle) {
            verify(movements).teleport(player, oracle, 0);
            assertThat(isInside()).isTrue();
            assertThat(play.pagesOf(player)).isEmpty();
        }

        @ParameterizedTest
        @ValueSource(ints = {31127, 31128, 31129, 31130, 31131, 31137, 31138, 31139, 31140, 31141})
        void guide_shouldLeadToTheRift_andTheWayBackStays(int guide) {
            play.talk(player, PRIEST_OF_DAWN);

            play.click(player, guide, "Dimensional");

            verify(movements).teleport(player, RIFT, 0);
            assertThat(play.pagesOf(player)).containsExactly("oracle.htm");
            assertThat(isInside()).isTrue();
            assertThePriestIsRemembered();
        }

        @Test
        void guide_shouldSendBackToTheTownOfThePriest_afterFestival() {
            play.talk(player, PRIEST_OF_DAWN);
            play.click(player, RIFT_POST, "Festival");

            play.click(player, FESTIVAL_GUIDE, "Return");

            verify(movements).teleport(player, HOME_OF_THE_PRIEST, 0);
        }

        @ParameterizedTest
        @ValueSource(ints = {31488, 31489, 31490, 31491, 31492, 31493})
        void festival_shouldOnlyShowThePage_whenNobodyIsRemembered(int post) {
            play.click(player, post, "Festival");

            verify(movements, never()).teleport(any(), any(), anyInt());
            assertThat(play.pagesOf(player)).containsExactly("oracle1.htm");
        }

        @ParameterizedTest
        @CsvSource({GATE_KEEPER + ", " + LINK_OF_THE_GATE_KEEPERS, ZIGGURAT + ", " + LINK_OF_THE_ZIGGURATS})
        void festival_shouldOnlyShowThePage_whenNoPriestIsRemembered(int npcId, String link) {
            play.click(player, npcId, link);
            clearInvocations(movements);

            play.click(player, RIFT_POST, "Festival");

            verify(movements, never()).teleport(any(), any(), anyInt());
            assertThat(play.pagesOf(player)).endsWith("oracle1.htm");
        }
    }

    @Nested
    class GateKeepers {
        static Stream<Arguments> refusals() {
            return Stream.of(null, LINK_OF_THE_GATE_KEEPERS)
                    .flatMap(link -> Stream.of(
                            Arguments.of(link, 19, 24, false, "1.htm", true),
                            Arguments.of(link, 20, 24, false, "1a.htm", true),
                            Arguments.of(link, 20, 23, false, "3.htm", false)));
        }

        @ParameterizedTest(name = "by {0}: {4}")
        @MethodSource("refusals")
        void talkAndLink_shouldRefuseByTheFirstThatHolds(
                String link, int level, int quests, boolean fragment, String page, boolean forgets) {
            play.talk(player, PRIEST_OF_DAWN);
            be(level, quests, fragment);

            comeThrough(GATE_KEEPER, link);

            verify(movements, never()).teleport(player, RIFT, 0);
            assertThat(play.pagesOf(player)).containsExactly(page);
            assertForgotten(forgets);
        }

        @Test
        void talk_shouldOfferTheWay() {
            play.talk(player, PRIEST_OF_DAWN);
            be(20, 23, true);

            play.talk(player, GATE_KEEPER);

            assertThat(play.pagesOf(player)).containsExactly("4.htm");
            assertNobodyIsRemembered();
        }

        @Test
        void yes_shouldLeadToTheRift() {
            play.click(player, GATE_KEEPER, LINK_OF_THE_GATE_KEEPERS);

            verify(movements).teleport(player, RIFT, 0);
            assertThat(play.pagesOf(player)).containsExactly("5a.htm");
        }

        @Test
        void questionAboutTheFragment_shouldForgetTheWayBack() {
            play.talk(player, PRIEST_OF_DAWN);

            play.click(player, GATE_KEEPER, "6.htm");

            assertThat(play.pagesOf(player)).containsExactly("6.htm");
            assertNobodyIsRemembered();
        }
    }

    @Nested
    class Ziggurats {
        static Stream<Arguments> refusals() {
            return Stream.of(null, LINK_OF_THE_ZIGGURATS)
                    .flatMap(link -> Stream.of(
                            Arguments.of(link, 19, 41, false, 0, "ziggurat_lowlevel.htm"),
                            Arguments.of(link, 20, 40, false, 0, "ziggurat_nofrag.htm"),
                            Arguments.of(link, 20, 40, true, 1_999, "ziggurat_noadena.htm"),
                            Arguments.of(link, 30, 40, true, 4_499, "ziggurat_noadena.htm"),
                            Arguments.of(link, 40, 40, true, 7_999, "ziggurat_noadena.htm"),
                            Arguments.of(link, 50, 40, true, 12_499, "ziggurat_noadena.htm"),
                            Arguments.of(link, 60, 40, true, 17_999, "ziggurat_noadena.htm"),
                            Arguments.of(link, 70, 40, true, 24_499, "ziggurat_noadena.htm")));
        }

        @ParameterizedTest(name = "by {0} at level {1}: {5}")
        @MethodSource("refusals")
        void talkAndLink_shouldRefuseByTheFirstThatHolds(
                String link, int level, int quests, boolean fragment, long adena, String page) {
            play.talk(player, PRIEST_OF_DAWN);
            be(level, quests, fragment);
            when(player.getAdena()).thenReturn(adena);

            comeThrough(ZIGGURAT, link);

            verifyNothingTakenAndNoRift();
            assertThat(play.pagesOf(player)).containsExactly(page);
            assertNobodyIsRemembered();
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = LINK_OF_THE_ZIGGURATS)
        void talkAndLink_shouldOnlyTell_whenThePlayerHasTooManyQuests(String link) {
            play.talk(player, PRIEST_OF_DAWN);
            be(20, 41, false);

            comeThrough(ZIGGURAT, link);

            verifyNothingTakenAndNoRift();
            verify(player).tell(MessageKey.YOU_HAVE_TOO_MANY_ONGOING_QUESTS);
            assertThat(play.pagesOf(player)).isEmpty();
            assertNobodyIsRemembered();
        }

        private void verifyNothingTakenAndNoRift() {
            verify(items, never()).take(any(), anyInt(), anyLong());
            verify(movements, never()).teleport(player, RIFT, 0);
        }

        @ParameterizedTest
        @CsvSource({
            "20, 2000",
            "29, 2000",
            "30, 4500",
            "39, 4500",
            "40, 8000",
            "49, 8000",
            "50, 12500",
            "59, 12500",
            "60, 18000",
            "69, 18000",
            "70, 24500",
            "85, 24500"
        })
        void talk_shouldOfferTheWay_toWhoHasThePriceOfTheLevel(int level, long price) {
            play.talk(player, PRIEST_OF_DAWN);
            be(level, 40, true);
            when(player.getAdena()).thenReturn(price);

            play.talk(player, ZIGGURAT);

            assertThat(play.pagesOf(player)).containsExactly("ziggurat.htm");
            assertThePriestIsRemembered();
        }

        @Test
        void yes_shouldNotLeadToTheRift_whenThePriceIsNotTaken() {
            when(items.take(eq(player), anyInt(), anyLong())).thenReturn(false);

            play.click(player, ZIGGURAT, LINK_OF_THE_ZIGGURATS);

            verify(movements, never()).teleport(any(), any(), anyInt());
            assertThat(play.pagesOf(player)).containsExactly("ziggurat_noadena.htm");
            assertNobodyIsRemembered();
        }

        @ParameterizedTest
        @CsvSource({
            "20, 2000",
            "29, 2000",
            "30, 4500",
            "39, 4500",
            "40, 8000",
            "49, 8000",
            "50, 12500",
            "59, 12500",
            "60, 18000",
            "69, 18000",
            "70, 24500",
            "85, 24500"
        })
        void yes_shouldLeadToTheRift_forThePriceOfTheLevel(int level, long price) {
            be(level, 40, true);
            when(player.getAdena()).thenReturn(price);

            play.click(player, ZIGGURAT, LINK_OF_THE_ZIGGURATS);

            verify(items).take(player, Inventory.ADENA_ID, price);
            verify(player).tell(ACCEPTED);
            verify(movements).teleport(player, RIFT, 0);
            assertThat(play.pagesOf(player)).containsExactly("ziggurat_rift.htm");
            assertThat(isInside()).isFalse();
        }
    }

    private void be(int level, int quests, boolean fragment) {
        when(player.getLevel()).thenReturn(level);
        questLog.when(() -> QuestLog.startedBy(player)).thenReturn(Collections.nCopies(quests, mock(Quest.class)));
        when(items.has(player, DIMENSIONAL_FRAGMENT)).thenReturn(fragment);
    }

    private void comeThrough(int npcId, String link) {
        if (link == null) {
            play.talk(player, npcId);
        } else {
            play.click(player, npcId, link);
        }
    }

    private void setInside(boolean inside) {
        WorldLoopExtension.runInPass(() -> SevenSignsDungeon.setInside(player, inside));
    }

    private boolean isInside() {
        return WorldLoopExtension.callInPass(() -> SevenSignsDungeon.holds(player));
    }

    private void assertForgotten(boolean forgotten) {
        if (forgotten) {
            assertNobodyIsRemembered();
        } else {
            assertThePriestIsRemembered();
        }
    }

    private void assertThePriestIsRemembered() {
        play.click(player, RIFT_POST, "Return");
        verify(movements).teleport(player, HOME_OF_THE_PRIEST, 0);
        assertThat(play.pagesOf(player)).endsWith("rift_back.htm");
    }

    private void assertNobodyIsRemembered() {
        play.click(player, RIFT_POST, "Return");
        assertThat(play.pagesOf(player)).endsWith("rift_back_unknown.htm");
    }

    static Stream<Arguments> priests() {
        return Stream.concat(
                IntStream.of(31078, 31079, 31080, 31081, 31082, 31083, 31084, 31692, 31694, 31997, 31168)
                        .mapToObj(priest -> Arguments.of(priest, ORACLE_OF_DAWN)),
                IntStream.of(31085, 31086, 31087, 31088, 31089, 31090, 31091, 31693, 31695, 31998, 31169)
                        .mapToObj(priest -> Arguments.of(priest, ORACLE_OF_DUSK)));
    }

    static Stream<Arguments> waysInside() {
        return waysIn().filter(way -> (Boolean) way.get()[3]);
    }

    static Stream<Arguments> waysIn() {
        return Stream.of(
                Arguments.of(31078, null, new Location(-80555, 150337, -3040), false),
                Arguments.of(31079, null, new Location(-13953, 121404, -2984), false),
                Arguments.of(31080, null, new Location(16354, 142820, -2696), false),
                Arguments.of(31081, null, new Location(83369, 149253, -3400), false),
                Arguments.of(31082, null, new Location(111386, 220858, -3544), false),
                Arguments.of(31083, null, new Location(83106, 53965, -1488), false),
                Arguments.of(31084, null, new Location(146983, 26595, -2200), false),
                Arguments.of(31692, null, new Location(148256, -55454, -2779), false),
                Arguments.of(31694, null, new Location(45664, -50318, -800), false),
                Arguments.of(31997, null, new Location(86795, -143078, -1341), false),
                Arguments.of(31168, null, new Location(115136, 74717, -2608), false),
                Arguments.of(31085, null, new Location(-82368, 151568, -3120), false),
                Arguments.of(31086, null, new Location(-14748, 123995, -3112), false),
                Arguments.of(31087, null, new Location(18482, 144576, -3056), false),
                Arguments.of(31088, null, new Location(81623, 148556, -3464), false),
                Arguments.of(31089, null, new Location(112486, 220123, -3592), false),
                Arguments.of(31090, null, new Location(82819, 54607, -1520), false),
                Arguments.of(31091, null, new Location(147570, 28877, -2264), false),
                Arguments.of(31693, null, new Location(149888, -56574, -2979), false),
                Arguments.of(31695, null, new Location(44528, -48370, -800), false),
                Arguments.of(31998, null, new Location(85129, -142103, -1542), false),
                Arguments.of(31169, null, new Location(116642, 77510, -2688), false),
                Arguments.of(31494, LINK_OF_THE_GATE_KEEPERS, new Location(-41572, 209731, -5087), true),
                Arguments.of(31495, LINK_OF_THE_GATE_KEEPERS, new Location(-52872, -250283, -7908), true),
                Arguments.of(31496, LINK_OF_THE_GATE_KEEPERS, new Location(45256, 123906, -5411), true),
                Arguments.of(31497, LINK_OF_THE_GATE_KEEPERS, new Location(46192, 170290, -4981), true),
                Arguments.of(31498, LINK_OF_THE_GATE_KEEPERS, new Location(111273, 174015, -5437), true),
                Arguments.of(31499, LINK_OF_THE_GATE_KEEPERS, new Location(-20604, -250789, -8165), true),
                Arguments.of(31500, LINK_OF_THE_GATE_KEEPERS, new Location(-21726, 77385, -5171), true),
                Arguments.of(31501, LINK_OF_THE_GATE_KEEPERS, new Location(140405, 79679, -5427), true),
                Arguments.of(31502, LINK_OF_THE_GATE_KEEPERS, new Location(-52366, 79097, -4741), true),
                Arguments.of(31503, LINK_OF_THE_GATE_KEEPERS, new Location(118311, 132797, -4829), true),
                Arguments.of(31504, LINK_OF_THE_GATE_KEEPERS, new Location(172185, -17602, -4901), true),
                Arguments.of(31505, LINK_OF_THE_GATE_KEEPERS, new Location(83000, 209213, -5439), true),
                Arguments.of(31506, LINK_OF_THE_GATE_KEEPERS, new Location(-19500, 13508, -4901), true),
                Arguments.of(31507, LINK_OF_THE_GATE_KEEPERS, new Location(12525, -248496, -9580), true),
                Arguments.of(31095, LINK_OF_THE_ZIGGURATS, new Location(-41561, 209225, -5087), false),
                Arguments.of(31096, LINK_OF_THE_ZIGGURATS, new Location(45242, 124466, -5413), false),
                Arguments.of(31097, LINK_OF_THE_ZIGGURATS, new Location(110711, 174010, -5439), false),
                Arguments.of(31098, LINK_OF_THE_ZIGGURATS, new Location(-22341, 77375, -5173), false),
                Arguments.of(31099, LINK_OF_THE_ZIGGURATS, new Location(-52889, 79098, -4741), false),
                Arguments.of(31100, LINK_OF_THE_ZIGGURATS, new Location(117760, 132794, -4831), false),
                Arguments.of(31101, LINK_OF_THE_ZIGGURATS, new Location(171792, -17609, -4901), false),
                Arguments.of(31102, LINK_OF_THE_ZIGGURATS, new Location(82564, 209207, -5439), false),
                Arguments.of(31103, LINK_OF_THE_ZIGGURATS, new Location(-41565, 210048, -5085), true),
                Arguments.of(31104, LINK_OF_THE_ZIGGURATS, new Location(45278, 123608, -5411), true),
                Arguments.of(31105, LINK_OF_THE_ZIGGURATS, new Location(111510, 174013, -5437), true),
                Arguments.of(31106, LINK_OF_THE_ZIGGURATS, new Location(-21489, 77372, -5171), true),
                Arguments.of(31107, LINK_OF_THE_ZIGGURATS, new Location(-52016, 79103, -4739), true),
                Arguments.of(31108, LINK_OF_THE_ZIGGURATS, new Location(118557, 132804, -4829), true),
                Arguments.of(31109, LINK_OF_THE_ZIGGURATS, new Location(172570, -17605, -4899), true),
                Arguments.of(31110, LINK_OF_THE_ZIGGURATS, new Location(83347, 209215, -5437), true),
                Arguments.of(31114, LINK_OF_THE_ZIGGURATS, new Location(42495, 143944, -5381), false),
                Arguments.of(31115, LINK_OF_THE_ZIGGURATS, new Location(45666, 170300, -4981), false),
                Arguments.of(31116, LINK_OF_THE_ZIGGURATS, new Location(77138, 78389, -5125), false),
                Arguments.of(31117, LINK_OF_THE_ZIGGURATS, new Location(139903, 79674, -5429), false),
                Arguments.of(31118, LINK_OF_THE_ZIGGURATS, new Location(-20021, 13499, -4901), false),
                Arguments.of(31119, LINK_OF_THE_ZIGGURATS, new Location(113418, 84535, -6541), false),
                Arguments.of(31120, LINK_OF_THE_ZIGGURATS, new Location(-52940, -250272, -7907), true),
                Arguments.of(31121, LINK_OF_THE_ZIGGURATS, new Location(46499, 170301, -4979), true),
                Arguments.of(31122, LINK_OF_THE_ZIGGURATS, new Location(-20280, -250785, -8163), true),
                Arguments.of(31123, LINK_OF_THE_ZIGGURATS, new Location(140673, 79680, -5437), true),
                Arguments.of(31124, LINK_OF_THE_ZIGGURATS, new Location(-19182, 13503, -4899), true),
                Arguments.of(31125, LINK_OF_THE_ZIGGURATS, new Location(12837, -248483, -9579), true));
    }
}
