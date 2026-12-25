/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

/** What passes between a player and a priest of the Seven Signs: stones, ancient adena, adena and the fee of the Dawn. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
class SignsPriestTest {
    private static final int BLUE = SevenSigns.SEAL_STONE_BLUE_ID;
    private static final int GREEN = SevenSigns.SEAL_STONE_GREEN_ID;
    private static final int RED = SevenSigns.SEAL_STONE_RED_ID;
    private static final int AGREEMENT = 6_388;
    private static final int FEE = 50_000;

    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 80, 1_000_000);
    private final SevenSigns signs = mock(SevenSigns.class);
    private final DawnPriest priest = mock(DawnPriest.class, CALLS_REAL_METHODS);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private SignsPriest talksTo = priest;
    private final ChangedSetting<ItemSettings> mostAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000000");
    private final int mostContribution = FeatureConfig.ALT_MAXIMUM_PLAYER_CONTRIB;
    private final int agreement = FeatureConfig.SSQ_MANORS_AGREEMENT_ID;
    private final int fee = FeatureConfig.SSQ_JOIN_DAWN_ADENA_FEE;
    private final boolean feeOfTheDawn = FeatureConfig.ALT_GAME_CASTLE_DAWN;

    @BeforeEach
    void comeToThePriest() {
        FeatureConfig.ALT_MAXIMUM_PLAYER_CONTRIB = 1_000_000;
        FeatureConfig.SSQ_MANORS_AGREEMENT_ID = AGREEMENT;
        FeatureConfig.SSQ_JOIN_DAWN_ADENA_FEE = FEE;
        FeatureConfig.ALT_GAME_CASTLE_DAWN = true;
        final MockedStatic<SevenSigns> event = mockStatic(SevenSigns.class, CALLS_REAL_METHODS);
        statics.add(event);
        event.when(SevenSigns::getInstance).thenReturn(signs);
        final MockedStatic<Talks> talks = mockStatic(Talks.class);
        statics.add(talks);
        talks.when(() -> Talks.npcOf(player)).thenAnswer(_ -> talksTo);
        final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
        statics.add(pages);
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        doNothing().when(priest).showChatWindow(any(Player.class), anyString());
        doNothing().when(priest).showChatWindow(any(Player.class));
        when(signs.isCompetitionPeriod()).thenReturn(true);
        when(player.getPlayerClass()).thenReturn(PlayerClass.GLADIATOR);
        items.adena();
        for (int id : new int[] {BLUE, GREEN, RED, AGREEMENT, Inventory.ANCIENT_ADENA_ID}) {
            items.template(id, "is_stackable", true);
        }
        items.template(SevenSigns.RECORD_SEVEN_SIGNS_ID);
    }

    @AfterEach
    void close() {
        statics.forEach(MockedStatic::close);
        items.close();
        mostAdena.close();
        FeatureConfig.ALT_MAXIMUM_PLAYER_CONTRIB = mostContribution;
        FeatureConfig.SSQ_MANORS_AGREEMENT_ID = agreement;
        FeatureConfig.SSQ_JOIN_DAWN_ADENA_FEE = fee;
        FeatureConfig.ALT_GAME_CASTLE_DAWN = feeOfTheDawn;
    }

    private void hold(int itemId, long count) {
        WorldLoopExtension.runInPass(
                () -> items.hold(player.getInventory(), ItemData.getInstance().getTemplate(itemId), count));
    }

    private long count(int itemId) {
        return WorldLoopExtension.<Long>callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }

    private void ask(String command) {
        WorldLoopExtension.runInPass(() -> priest.onBypassFeedback(player, "SevenSigns " + command));
    }

    private int handle() {
        return player.getObjectId();
    }

    @Nested
    class StonesForAncientAdena {
        @ParameterizedTest(name = "4 of 10 stones {0}: {1} ancient adena")
        @CsvSource({"6360, 12", "6361, 20", "6362, 40"})
        void exchange_shouldPayTheValueOfTheColour(int stone, int paid) {
            hold(stone, 10);

            ask("18 " + stone + " 4");

            assertThat(count(stone)).isEqualTo(6);
            assertThat(count(Inventory.ANCIENT_ADENA_ID)).isEqualTo(paid);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"11", "0", "-4", "many"})
        void exchange_shouldChangeNothing_forACountThePlayerDoesNotHave(String asked) {
            hold(BLUE, 10);

            ask("18 6360 " + asked);

            assertThat(count(BLUE)).isEqualTo(10);
            assertThat(count(Inventory.ANCIENT_ADENA_ID)).isZero();
        }

        @Test
        void exchange_shouldTakeStonesOfEveryColour_whenAllAreAskedFor() {
            hold(BLUE, 1);
            hold(RED, 2);

            ask("17 4");

            assertThat(count(BLUE) + count(RED)).isZero();
            assertThat(count(Inventory.ANCIENT_ADENA_ID)).isEqualTo(3 + 20);
        }
    }

    @Nested
    class AncientAdenaForAdena {
        @Test
        void exchange_shouldPayOneForOne() {
            hold(Inventory.ANCIENT_ADENA_ID, 500);

            ask("7 200");

            assertThat(count(Inventory.ANCIENT_ADENA_ID)).isEqualTo(300);
            assertThat(count(Inventory.ADENA_ID)).isEqualTo(200);
        }

        @ParameterizedTest(name = "{0} with {1} adena in the bag")
        @CsvSource({"501, 100", "0, 100", "-1, 100", "all, 100", "200, 999900"})
        void exchange_shouldChangeNothing_whenItCannotBeDone(String asked, long held) {
            hold(Inventory.ANCIENT_ADENA_ID, 500);
            hold(Inventory.ADENA_ID, held);

            ask("7 " + asked);

            assertThat(count(Inventory.ANCIENT_ADENA_ID)).isEqualTo(500);
            assertThat(count(Inventory.ADENA_ID)).isEqualTo(held);
        }
    }

    @Nested
    class Contribution {
        @ParameterizedTest(name = "score {0}: {1} of 10 stones")
        @CsvSource({"0, 10", "999990, 3", "1000000, 0"})
        void contribute_shouldTakeNoMoreStonesThanTheScoreHasRoomFor(int score, int taken) {
            when(signs.getPlayerContribScore(handle())).thenReturn(score);
            hold(BLUE, 10);

            ask("21 6360 10");

            assertThat(count(BLUE)).isEqualTo(10 - taken);
            if (taken > 0) {
                verify(signs).addPlayerStoneContrib(handle(), taken, 0, 0);
            } else {
                verify(signs, never()).addPlayerStoneContrib(anyInt(), anyLong(), anyLong(), anyLong());
            }
        }

        /** The dearest first: 8 red are 80 points, 4 green the 20 that are left. */
        @Test
        void contribute_shouldBeginWithTheDearestStones_whenAllAreGiven() {
            when(signs.getPlayerContribScore(handle())).thenReturn(999_900);
            hold(RED, 8);
            hold(GREEN, 5);
            hold(BLUE, 10);

            ask("6 4");

            verify(signs).addPlayerStoneContrib(handle(), 0, 4, 8);
            assertThat(List.of(count(RED), count(GREEN), count(BLUE))).containsExactly(0L, 1L, 10L);
        }

        @ParameterizedTest(name = "in the competition: {0}, asks for {1} of 10")
        @CsvSource({"false, 10", "true, 11", "true, -1", "true, some"})
        void contribute_shouldTakeNothing(boolean competition, String asked) {
            when(signs.isCompetitionPeriod()).thenReturn(competition);
            hold(BLUE, 10);

            ask("21 6360 " + asked);

            assertThat(count(BLUE)).isEqualTo(10);
            verify(signs, never()).addPlayerStoneContrib(anyInt(), anyLong(), anyLong(), anyLong());
        }
    }

    @Nested
    class Reward {
        @ParameterizedTest(name = "in the validation: {0}, side {1} of the winner 2: {2}")
        @CsvSource({"true, 2, 500", "true, 1, 0", "false, 2, 0"})
        void reward_shouldBePaidOnce_andOnlyToTheWinners(boolean validation, int side, int paid) {
            when(signs.isSealValidationPeriod()).thenReturn(validation);
            when(signs.getPlayerCabal(handle())).thenReturn(side);
            when(signs.getCabalHighestScore()).thenReturn(SevenSigns.CABAL_DAWN);
            when(signs.getAncientAdenaReward(handle(), true)).thenReturn(500, 0);

            ask("9");
            ask("9");

            assertThat(count(Inventory.ANCIENT_ADENA_ID)).isEqualTo(paid);
        }
    }

    @Nested
    class Join {
        /** The agreement of a lord of the manor goes first; before the second class transfer it costs nothing. */
        @ParameterizedTest(name = "{0}, castle {1}, {2} agreements, {3} adena: joins {4}, {5} and {6} left")
        @CsvSource({
            "GLADIATOR, 0, 0, 50000, true, 0, 0",
            "GLADIATOR, 0, 1, 50000, true, 0, 50000",
            "GLADIATOR, 0, 0, 49999, false, 0, 49999",
            "GLADIATOR, 3, 0, 50000, true, 0, 50000",
            "WARRIOR, 0, 0, 50000, true, 0, 50000",
            "FIGHTER, 0, 0, 50000, false, 0, 50000"
        })
        void join_shouldTakeTheFeeOfTheDawn(
                PlayerClass playerClass,
                int castle,
                int agreements,
                long adena,
                boolean joins,
                long agreementsLeft,
                long adenaLeft) {
            when(player.getPlayerClass()).thenReturn(playerClass);
            final Clan clan = mock(Clan.class);
            when(clan.getCastleId()).thenReturn(castle);
            when(player.getClan()).thenReturn(clan);
            hold(Inventory.ADENA_ID, adena);
            if (agreements > 0) {
                hold(AGREEMENT, agreements);
            }

            ask("4 2 1");

            verifyJoined(joins);
            assertThat(count(AGREEMENT)).isEqualTo(agreementsLeft);
            assertThat(count(Inventory.ADENA_ID)).isEqualTo(adenaLeft);
        }

        @ParameterizedTest(name = "{0}, in the competition: {1}, a member already: {2}")
        @CsvSource({"4 1 1, true, false", "4 2 4, true, false", "4 2 1, false, false", "4 2 1, true, true"})
        void join_shouldTakeNothing_forWhatThePriestDoesNotOffer(String asked, boolean competition, boolean member) {
            when(signs.isCompetitionPeriod()).thenReturn(competition);
            when(signs.getPlayerCabal(handle())).thenReturn(member ? SevenSigns.CABAL_DAWN : SevenSigns.CABAL_NULL);
            hold(Inventory.ADENA_ID, FEE);

            ask(asked);

            verifyJoined(false);
            assertThat(count(Inventory.ADENA_ID)).isEqualTo(FEE);
        }

        private void verifyJoined(boolean joined) {
            if (joined) {
                verify(signs).setPlayerInfo(handle(), SevenSigns.CABAL_DAWN, SevenSigns.SEAL_AVARICE);
            } else {
                verify(signs, never()).setPlayerInfo(anyInt(), anyInt(), anyInt());
            }
        }
    }

    @ParameterizedTest(name = "with {0} adena: {1} records")
    @CsvSource({"500, 1", "499, 0"})
    void record_shouldCostFiveHundred(long adena, int records) {
        hold(Inventory.ADENA_ID, adena);

        ask("2");

        assertThat(count(SevenSigns.RECORD_SEVEN_SIGNS_ID)).isEqualTo(records);
        assertThat(count(Inventory.ADENA_ID)).isEqualTo(records == 1 ? 0 : adena);
    }

    /** The page of another priest may still be open. */
    @Test
    void priest_shouldDealOnlyWithWhoTalksToIt() {
        hold(Inventory.ADENA_ID, 500);
        talksTo = mock(DuskPriest.class);

        ask("2");

        assertThat(count(Inventory.ADENA_ID)).isEqualTo(500);
    }
}
