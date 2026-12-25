/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.CastleChamberlain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Duration;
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
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("FeatureConfig")
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
class CastleChamberlainTest {
    private static final int CLAN_ID = 7;
    private static final long MAX_ADENA = 1_000;

    private final CastleChamberlain script = mock(CastleChamberlain.class, CALLS_REAL_METHODS);
    private final Castle castle = mock(Castle.class);
    private final Npc chamberlain = mock(Npc.class);
    private final Player lord = mock(Player.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private MockedStatic<ItemData> items;
    private MockedStatic<SevenSigns> sevenSigns;
    private final ChangedSetting<ItemSettings> maxAdena =
            ChangedSetting.of(GameSettings.ITEM, "max-adena=" + MAX_ADENA);

    @BeforeEach
    void lordFacesTheChamberlain() {
        when(chamberlain.getCastle()).thenReturn(castle);
        when(castle.getOwnerId()).thenReturn(CLAN_ID);
        when(castle.getSiege()).thenReturn(mock(Siege.class));
        when(lord.getClan()).thenReturn(mock(Clan.class));
        when(lord.getClanId()).thenReturn(CLAN_ID);
        when(lord.hasAccess(ClanAccess.CASTLE_VAULT)).thenReturn(true);
        when(lord.getInventory()).thenReturn(inventory);
        when(lord.getPort()).thenReturn(ClientPort.DETACHED);
        doAnswer(call -> call.getArgument(1)).when(script).getHtm(any(), anyString());

        final ItemData data = mock(ItemData.class);
        when(data.getTemplate(Inventory.ADENA_ID)).thenReturn(mock(ItemTemplate.class));
        items = mockStatic(ItemData.class);
        items.when(ItemData::getInstance).thenReturn(data);
        sevenSigns = mockStatic(SevenSigns.class);
        sevenSigns.when(SevenSigns::getInstance).thenReturn(mock(SevenSigns.class));
    }

    @AfterEach
    void tearDown() {
        items.close();
        sevenSigns.close();
        maxAdena.close();
    }

    @Nested
    class CastBuff {
        @ParameterizedTest(name = "level {0}, number {1}: {2}")
        @CsvSource({
            "5, 0, true",
            "5, 5, true",
            "5, 13, true",
            "5, 14, false",
            "5, 27, false",
            "8, 4, true",
            "8, 5, false",
            "8, 13, false",
            "8, 14, true",
            "8, 27, true",
            "8, 28, false",
            "8, -1, false"
        })
        void castBuff_shouldGiveWhatThePageOfTheLevelLists(int level, int number, boolean given) {
            final Castle.CastleFunction support = mock(Castle.CastleFunction.class);
            when(support.getLevel()).thenReturn(level);
            when(castle.getFunction(Castle.FUNC_SUPPORT)).thenReturn(support);
            when(lord.hasAccess(ClanAccess.CASTLE_FUNCTIONS)).thenReturn(true);
            when(chamberlain.getCurrentMp()).thenReturn(1_000.0);
            final SkillData skills = mock(SkillData.class);
            when(skills.getSkill(anyInt(), anyInt())).thenReturn(mock(Skill.class));

            try (MockedStatic<SkillData> data = mockStatic(SkillData.class)) {
                data.when(SkillData::getInstance).thenReturn(skills);
                say("cast_buff " + number);
            }

            verify(chamberlain, times(given ? 1 : 0)).doCast(any(Skill.class));
        }
    }

    @Nested
    class Prices {
        @BeforeEach
        void letTheLordDecide() {
            when(lord.hasAccess(ClanAccess.CASTLE_MANAGE_FUNCTIONS)).thenReturn(true);
        }

        @Test
        void setFunc_shouldAskForTheFeeOfTheLevel() {
            say("set_func " + Castle.FUNC_RESTORE_MP + " 50");

            verify(castle)
                    .updateFunctions(
                            lord,
                            Castle.FUNC_RESTORE_MP,
                            50,
                            65_000,
                            Duration.ofDays(7).toMillis(),
                            true);
        }

        @ParameterizedTest(name = "the Seal of Strife belongs to {0}: {1}")
        @CsvSource({
            SevenSigns.CABAL_NULL + ", 4000000",
            SevenSigns.CABAL_DUSK + ", 12000000",
            SevenSigns.CABAL_DAWN + ", 3200000"
        })
        void upgradeTrap_shouldCostWhatTheHolderOfTheSealMakesOfIt(int cabal, int price) {
            when(SevenSigns.getInstance().getSealOwner(SevenSigns.SEAL_STRIFE)).thenReturn(cabal);
            try (MockedStatic<TerritoryWarManager> wars = mockStatic(TerritoryWarManager.class)) {
                wars.when(TerritoryWarManager::getInstance).thenReturn(mock(TerritoryWarManager.class));

                when(lord.getAdena()).thenReturn((long) price - 1);
                assertThat(say("upgrade_trap_confirm 1 2")).isEqualTo("chamberlain-09.html");

                when(lord.getAdena()).thenReturn((long) price);
                assertThat(say("upgrade_trap_confirm 1 2")).isEqualTo("chamberlain-20.html");
            }
        }
    }

    @Nested
    class Withdraw {
        @ParameterizedTest
        @ValueSource(strings = {"-500", "0", "99999999999999999999"})
        void withdraw_shouldAnswerWithTheMainDialog_whenTheAmountIsWrong(String amount) {
            when(castle.getTreasury()).thenReturn(MAX_ADENA);

            final String actual = say("withdraw " + amount);

            assertThat(actual).isEqualTo("chamberlain-01.html");
            verify(castle, never()).withdraw(anyLong());
            verifyNoAdenaGiven();
        }

        @Test
        void withdraw_shouldRefuse_whenTheLordCannotHoldTheAdena() {
            when(castle.getTreasury()).thenReturn(MAX_ADENA);
            when(inventory.getAdenaIncludingPending()).thenReturn(900L);

            say("withdraw 101");

            verify(castle, never()).withdraw(anyLong());
            verifyNoAdenaGiven();
            verify(lord).tell(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
        }

        @Test
        void withdraw_shouldGiveNothing_whenTheTreasuryDidNotPay() {
            when(castle.getTreasury()).thenReturn(MAX_ADENA);
            when(castle.withdraw(200)).thenReturn(false);

            say("withdraw 200");

            verify(castle).withdraw(200);
            verifyNoAdenaGiven();
        }

        @Test
        void withdraw_shouldTakeFromTheTreasuryAndGiveTheAdena_inOneMove() {
            final List<String> actual = new ArrayList<>();
            when(castle.getTreasury()).thenReturn(MAX_ADENA);
            when(castle.withdraw(200)).thenAnswer(_ -> {
                actual.add(
                        "treasury paid, moving " + WorldPartition.writeBehind().isMoving());
                return true;
            });
            when(inventory.adenaRoom()).thenReturn(MAX_ADENA);
            when(inventory.addItem(eq(ItemProcessType.QUEST), eq(Inventory.ADENA_ID), eq(200L), any(), any()))
                    .thenAnswer(_ -> {
                        actual.add("adena given, moving "
                                + WorldPartition.writeBehind().isMoving());
                        return null;
                    });

            say("withdraw 200");

            assertThat(actual).containsExactly("treasury paid, moving true", "adena given, moving true");
        }

        private void verifyNoAdenaGiven() {
            verify(inventory, never()).addItem(any(), anyInt(), anyLong(), any(), any());
        }
    }

    @Nested
    class Deposit {
        @BeforeEach
        void fillThePurse() {
            when(lord.getAdena()).thenReturn(500L);
        }

        @Test
        void deposit_shouldRefuse_whenTheTreasuryCannotHoldTheAmount() {
            when(castle.getTreasury()).thenReturn(900L);

            say("deposit 101");

            verify(castle, never()).deposit(anyLong());
            verify(inventory, never()).planTake(anyInt(), anyLong(), eq(true), any());
            verify(lord).tell(MessageKey.YOU_HAVE_EXCEEDED_THE_STORAGE_CAPACITY_OF_THE_CASTLE_S_VAULT);
        }

        @Test
        void deposit_shouldLeaveTheTreasury_whenTheAdenaWasNotTaken() {
            when(inventory.planTake(eq(Inventory.ADENA_ID), eq(100L), eq(true), any()))
                    .thenReturn(1L);

            say("deposit 100");

            verify(inventory).planTake(eq(Inventory.ADENA_ID), eq(100L), eq(true), any());
            verify(castle, never()).deposit(anyLong());
        }

        @Test
        void deposit_shouldTakeNoAdena_whenAGmStandsInACastleWithoutAnOwner() {
            when(castle.getOwnerId()).thenReturn(0);
            when(lord.isGM()).thenReturn(true);

            say("deposit 100");

            verify(inventory, never()).planTake(anyInt(), anyLong(), eq(true), any());
        }

        @Test
        void deposit_shouldFillTheTreasuryAndTakeTheAdena_whenTheTreasuryHasRoom() {
            when(castle.getTreasury()).thenReturn(900L);

            say("deposit 100");

            verify(castle).deposit(100);
            verify(inventory).planTake(eq(Inventory.ADENA_ID), eq(100L), eq(true), any());
        }
    }

    /** What decides a fight for the castle. */
    @Nested
    class FoughtOver {
        private static final int GATE = 19210001;
        private static final int OTHER_WING = 19210002;
        private static final String GATES = GATE + " " + OTHER_WING;

        private final TerritoryWarManager territories = mock(TerritoryWarManager.class);
        private MockedStatic<TerritoryWarManager> territoryWars;

        @BeforeEach
        void aLordWithEveryRight() {
            territoryWars = mockStatic(TerritoryWarManager.class);
            territoryWars.when(TerritoryWarManager::getInstance).thenReturn(territories);
            when(lord.hasAccess(any(ClanAccess.class))).thenReturn(true);
            when(lord.getAdena()).thenReturn(Long.MAX_VALUE);
            when(castle.getDoor(GATE)).thenReturn(mock(Door.class));
        }

        @AfterEach
        void releaseTheWar() {
            territoryWars.close();
        }

        @Test
        void onEvent_shouldServeTheLord_inPeace() {
            assertThat(say("upgrade_doors_confirm 1 2 " + GATES)).isEqualTo("chamberlain-16.html");
            assertThat(say("upgrade_trap_confirm 1 2")).isEqualTo("chamberlain-20.html");
            assertThat(say("doors")).endsWith("-d.html");
            assertThat(say("operate_door 1 " + GATES)).isEqualTo("chamberlain-05.html");
            assertThat(say("banish_foreigner_show")).isEqualTo("chamberlain-10.html");
            assertThat(say("banish_foreigner")).isEqualTo("chamberlain-11.html");

            verify(castle).setDoorUpgrade(GATE, 2);
            verify(castle).setDoorUpgrade(OTHER_WING, 2);
            verify(castle).setTrapUpgrade(1, 2);
            verify(castle).openCloseDoor(lord, GATE, true);
            verify(castle).openCloseDoor(lord, OTHER_WING, true);
            verify(castle).banishForeigners();
        }

        @Test
        void siegeFunctions_shouldShowTheUpgrades_inPeace() {
            final int giran = 3;
            final Fort contracted = mock(Fort.class);
            when(contracted.getFortState()).thenReturn(2);
            final FortManager forts = mock(FortManager.class);
            when(forts.getFortById(anyInt())).thenReturn(contracted);
            final SevenSigns results = mock(SevenSigns.class);
            when(results.isCompResultsPeriod()).thenReturn(true);
            sevenSigns.when(SevenSigns::getInstance).thenReturn(results);
            when(castle.getResidenceId()).thenReturn(giran);

            try (MockedStatic<FortManager> fortManager = mockStatic(FortManager.class)) {
                fortManager.when(FortManager::getInstance).thenReturn(forts);

                assertThat(say("siege_functions")).isEqualTo("chamberlain-12.html");
            }
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "siege_functions",
                    "upgrade_doors_confirm 1 2 " + GATES,
                    "upgrade_trap_confirm 1 2",
                    "doors",
                    "operate_door 1 " + GATES,
                    "operate_door 0 " + GATES,
                    "banish_foreigner_show",
                    "banish_foreigner"
                })
        void onEvent_shouldRefuse_inASiegeAndInAWarOfTheTerritories(String event) {
            final Siege siege = mock(Siege.class);
            when(castle.getSiege()).thenReturn(siege);

            when(siege.isInProgress()).thenReturn(true);
            assertThat(say(event)).as("siege").isEqualTo("chamberlain-08.html");
            when(siege.isInProgress()).thenReturn(false);
            when(territories.isTWInProgress()).thenReturn(true);
            assertThat(say(event)).as("war").isEqualTo("chamberlain-08.html");

            verify(castle, never()).setDoorUpgrade(anyInt(), anyInt());
            verify(castle, never()).setTrapUpgrade(anyInt(), anyInt());
            verify(castle, never()).openCloseDoor(any(), anyInt(), anyBoolean());
            verify(castle, never()).banishForeigners();
            verify(inventory, never()).planTake(anyInt(), anyLong(), eq(true), any());
        }
    }

    @Nested
    class SetTax {
        @ParameterizedTest
        @ValueSource(strings = {"-1", "16", "99999999999"})
        void setTax_shouldAnswerWithTheRange_whenTheRateIsOutOfIt(String rate) {
            say("set_tax " + rate);

            verify(castle, never()).setTaxPercent(anyInt());
            final ArgumentCaptor<HtmlDialog> actual = ArgumentCaptor.forClass(HtmlDialog.class);
            verify(lord).showHtml(actual.capture());
            assertThat(actual.getValue().getHtml()).contains("castletoohightaxrate.html");
        }
    }

    @Nested
    class BuyDawnTickets {
        private int quantity;
        private int bundle;

        @BeforeEach
        void competitionOfTheSevenSigns() {
            quantity = FeatureConfig.SSQ_DAWN_TICKET_QUANTITY;
            bundle = FeatureConfig.SSQ_DAWN_TICKET_BUNDLE;
            FeatureConfig.SSQ_DAWN_TICKET_QUANTITY = 300;
            FeatureConfig.SSQ_DAWN_TICKET_BUNDLE = 10;
            final SevenSigns competition = mock(SevenSigns.class);
            when(competition.getPlayerCabal(anyInt())).thenReturn(SevenSigns.CABAL_DAWN);
            when(competition.isCompetitionPeriod()).thenReturn(true);
            sevenSigns.when(SevenSigns::getInstance).thenReturn(competition);
            when(chamberlain.isMyLord(lord)).thenReturn(true);
        }

        @AfterEach
        void restoreTheTickets() {
            FeatureConfig.SSQ_DAWN_TICKET_QUANTITY = quantity;
            FeatureConfig.SSQ_DAWN_TICKET_BUNDLE = bundle;
        }

        @Test
        void manorsCertConfirm_shouldGiveNoTickets_whenTheAdenaWasNotTaken() {
            when(inventory.planTake(eq(Inventory.ADENA_ID), anyLong(), eq(true), any()))
                    .thenReturn(1L);

            say("manors_cert_confirm");

            verify(inventory).planTake(eq(Inventory.ADENA_ID), anyLong(), eq(true), any());
            verify(castle, never()).setTicketBuyCount(anyInt());
        }
    }

    private String say(String event) {
        return WorldLoopExtension.callInPass(() -> script.onEvent(event, chamberlain, lord));
    }
}
