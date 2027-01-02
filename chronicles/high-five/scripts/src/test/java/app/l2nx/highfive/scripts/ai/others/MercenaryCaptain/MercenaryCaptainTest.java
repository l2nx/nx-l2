/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.MercenaryCaptain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.territory.TerritoryWarSettings;
import app.l2nx.highfive.territory.TerritoryWars;
import app.l2nx.highfive.territory.view.TerritoryWarShown;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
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
class MercenaryCaptainTest {
    private static final int CAPTAIN_OF_GIRAN = 36483;
    private static final int GIRAN = 3;
    private static final int BADGE_OF_GIRAN = 13759;
    private static final int BADGE_OF_DION = 13758;

    private final TerritoryWarSettings settings = mock(TerritoryWarSettings.class);
    private final TerritoryWars wars = mock(TerritoryWars.class);
    private final Bag bag = new Bag();
    private final Multisells multisells = mock(Multisells.class);
    private final Speech speech = mock(Speech.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Siege siege = mock(Siege.class);
    private ScriptPlay play;
    private Player player;
    private Npc captain;

    @BeforeEach
    void setUp() {
        when(settings.badges()).thenReturn(new TerritoryWarSettings.Badges(100, 50, 80));
        play = new ScriptPlay(
                new MercenaryCaptain(settings, wars, bag, multisells, speech, spawns, ScriptPlay.timers()));
        player = play.player();
        when(player.getLevel()).thenReturn(40);
        when(player.getPlayerClass()).thenReturn(PlayerClass.GLADIATOR);
        captain = captain(CAPTAIN_OF_GIRAN, GIRAN);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    private Npc captain(int npcId, int castleId) {
        final Npc npc = play.npc(npcId);
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(castleId);
        when(castle.getSiege()).thenReturn(siege);
        when(npc.getCastle()).thenReturn(castle);
        return npc;
    }

    @Nested
    class TheClick {
        @ParameterizedTest(name = "level {0}, {1}, lord {2}, siege {3}, war {4}: {5}")
        @CsvSource({
            "39, GLADIATOR, false, false, false, 36481-08.html",
            "39, GLADIATOR, true, false, false, 36481-08.html",
            "40, WARRIOR, false, false, false, 36481-08.html",
            "40, GLADIATOR, false, false, false, 36483-01.html",
            "40, GLADIATOR, false, true, false, 36481-06.html",
            "40, GLADIATOR, false, false, true, 36481-06.html",
            "40, GLADIATOR, true, false, false, 36481-04.html",
            "40, GLADIATOR, true, true, false, 36481-05.html",
            "40, GLADIATOR, true, false, true, 36481-05.html"
        })
        void firstTalk_shouldOpenThePage(
                int level, PlayerClass of, boolean lord, boolean besieged, boolean atWar, String page) {
            when(player.getLevel()).thenReturn(level);
            when(player.getPlayerClass()).thenReturn(of);
            when(captain.isMyLord(player)).thenReturn(lord);
            when(siege.isInProgress()).thenReturn(besieged);
            when(wars.isOn()).thenReturn(atWar);

            play.firstTalk(player, captain);

            assertThat(play.pagesOf(player)).containsExactly(page);
        }
    }

    @Nested
    class TheGoods {
        @Test
        void prices_shouldStandOnThePage() {
            play.write("36481-03.html", "%strider% or %gstrider%");

            play.click(player, captain, "36481-03.html");

            assertThat(play.pagesOf(player)).containsExactly("50 or 80");
        }

        @ParameterizedTest(name = "{0}: {1} for {2} badges")
        @CsvSource({"0, 4422, 50", "1, 4423, 50", "2, 4424, 50", "3, 14819, 80"})
        void strider_shouldCostBadgesOfItsCaptain(int number, int strider, long price) {
            bag.with(BADGE_OF_DION, 500).with(BADGE_OF_GIRAN, price - 1);
            play.click(player, captain, "strider " + number);
            assertThat(bag.content()).isEqualTo(Map.of(BADGE_OF_DION, 500L, BADGE_OF_GIRAN, price - 1));

            bag.with(BADGE_OF_GIRAN, 1);
            play.click(player, captain, "strider " + number);

            assertThat(bag.content()).isEqualTo(Map.of(BADGE_OF_DION, 500L, strider, 1L));
            assertThat(play.pagesOf(player)).containsExactly("36481-07.html", "36481-09.html");
        }

        @Test
        void strider_shouldBeAGift_whenThePriceIsZero() {
            when(settings.badges()).thenReturn(new TerritoryWarSettings.Badges(100, 0, 80));

            play.click(player, captain, "strider 1");

            assertThat(bag.content()).isEqualTo(Map.of(4423, 1L));
        }

        @ParameterizedTest(name = "{0} with {1}: {2}")
        @CsvSource({"elite, 13767, 679", "top-elite, 13768, 688"})
        void goods_shouldBeThoseOfTheCastle_withTheCertificate(String link, int certificate, int list) {
            play.click(player, captain, link);
            assertThat(play.pagesOf(player)).containsExactly("36481-10.html");
            verifyNoInteractions(multisells);

            bag.with(certificate, 1);
            play.click(player, captain, link);

            verify(multisells).open(captain, player, list);
            assertThat(bag.count(player, certificate)).isEqualTo(1);
        }

        @Test
        void territory_shouldOpenTheWindowOfTheWar() {
            final TerritoryWarShown shown = TerritoryWarShown.builder()
                    .territoryId(83)
                    .territories(List.of())
                    .build();
            try (MockedStatic<NpcServices> services = mockStatic(NpcServices.class);
                    MockedStatic<TerritoryWarShown> window = mockStatic(TerritoryWarShown.class)) {
                window.when(() -> TerritoryWarShown.of(GIRAN, player)).thenReturn(shown);

                play.click(player, captain, "territory");

                services.verify(() -> NpcServices.open(player, NpcService.TERRITORY_WAR_REGISTRATION, captain));
            }
            verify(player).tell(shown);
        }
    }

    @Nested
    class TheCall {
        private static final Duration AN_HOUR = Duration.ofHours(1);

        @Test
        void captain_shouldShoutEveryHour_untilHeIsGone() {
            when(wars.isOn()).thenReturn(true);
            play.spawn(captain);

            play.pass(AN_HOUR.minusSeconds(1));
            verifyNoInteractions(speech);
            play.pass(Duration.ofSeconds(1));
            play.pass(AN_HOUR);
            verify(speech, times(2)).shout(captain, NpcStringId.CHARGE_CHARGE_CHARGE);

            WorldLoopExtension.runInPass(() -> Lives.end(captain));
            play.pass(AN_HOUR);
            verifyNoMoreInteractions(speech);
        }

        @Test
        void captain_shouldShout_whenHeStoodThereBeforeTheScripts() {
            when(wars.isOn()).thenReturn(true);
            when(spawns.findAll(CAPTAIN_OF_GIRAN)).thenReturn(List.of(captain));

            play.start();
            play.pass(AN_HOUR);

            verify(speech).shout(captain, NpcStringId.CHARGE_CHARGE_CHARGE);
            verifyNoMoreInteractions(speech);
        }

        @ParameterizedTest(name = "roll {0}: {1}")
        @CsvSource({
            "0, COURAGE_AMBITION_PASSION_MERCENARIES_WHO_WANT_TO_REALIZE_THEIR_DREAM_OF_FIGHTING_IN_THE_TERRITORY_WAR_COME_TO_ME_FORTUNE_AND_GLORY_ARE_WAITING_FOR_YOU",
            "1, DO_YOU_WISH_TO_FIGHT_ARE_YOU_AFRAID_NO_MATTER_HOW_HARD_YOU_TRY_YOU_HAVE_NOWHERE_TO_RUN_BUT_IF_YOU_FACE_IT_HEAD_ON_OUR_MERCENARY_TROOP_WILL_HELP_YOU_OUT"
        })
        void captain_shouldCallForFighters_whileThereIsNoWar(int roll, NpcStringId line) {
            final RandomGenerator dice = new RandomGenerator() {
                @Override
                public long nextLong() {
                    return 0;
                }

                @Override
                public int nextInt(int bound) {
                    return roll;
                }
            };
            play.spawn(captain);

            try (FixedClockBinding _ = FixedClockBinding.bind(
                    new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice)) {
                play.pass(AN_HOUR);
            }

            verify(speech).shout(captain, line);
            verify(speech).shout(any(), any());
        }
    }
}
