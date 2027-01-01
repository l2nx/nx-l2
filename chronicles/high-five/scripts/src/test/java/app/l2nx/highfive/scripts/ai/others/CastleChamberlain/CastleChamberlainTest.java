/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.CastleChamberlain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportType;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.manor.CastleManorManager;
import app.l2nx.highfive.manor.ManorSettings;
import app.l2nx.highfive.manor.view.CropPlanShown;
import app.l2nx.highfive.manor.view.CropProcurementShown;
import app.l2nx.highfive.manor.view.ManorBasicsShown;
import app.l2nx.highfive.manor.view.SeedPlanShown;
import app.l2nx.highfive.manor.view.SeedProductionShown;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcManorBypass;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Castle.CastleFunction;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.manor.CropProcure;
import app.l2nx.highfive.mechanics.siege.manor.Seed;
import app.l2nx.highfive.mechanics.siege.manor.SeedProduction;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.residence.CastlePart;
import app.l2nx.highfive.residence.CastlePayments;
import app.l2nx.highfive.residence.RentTerms;
import app.l2nx.highfive.script.PlayerPlay;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.sevensigns.SevenSignsSettings;
import app.l2nx.highfive.shop.ShopTerms;
import app.l2nx.highfive.shop.Shops;
import app.l2nx.highfive.siege.CastlesAtWar;
import app.l2nx.highfive.siege.FortContracts;
import app.l2nx.highfive.siege.FortContracts.Answer;
import app.l2nx.highfive.territory.view.TerritoryWarShown;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.TeleportLists;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.MANOR")
@ResourceLock("GameSettings.SEVEN_SIGNS")
class CastleChamberlainTest {
    private static final int CLAN_ID = 7;
    private static final int GLUDIO = 1;
    private static final int GIRAN = 3;
    private static final int ADEN = 5;
    private static final int RUNE = 8;
    private static final Map<Integer, Integer> CHAMBERLAINS =
            Map.of(1, 35100, 2, 35142, 3, 35184, 4, 35226, 5, 35274, 6, 35316, 7, 35363, 8, 35509, 9, 35555);

    private static final String MAIN = "chamberlain-01.html";
    private static final String NOT_ENOUGH_ADENA = "chamberlain-09.html";
    private static final String NOT_NOW = "chamberlain-08.html";
    private static final String NOT_FOR_YOU = "chamberlain-21.html";
    private static final String GATE_OF_GIRAN = "23220001 23220002";
    private static final int CROWN = 6841;
    private static final int BUFF_COST = 50;

    /** One for all tests: the script looks each of its buffs up once. */
    private static final Skill BUFF = buff();

    private final CastlePayments payments = mock(CastlePayments.class);
    private final CastlesAtWar war = mock(CastlesAtWar.class);
    private final FortContracts contracts = mock(FortContracts.class);
    private final SevenSigns sevenSigns = mock(SevenSigns.class);
    private final CastleManorManager manor = mock(CastleManorManager.class);
    private final Shops shops = mock(Shops.class);
    private final TeleportLists teleports = mock(TeleportLists.class);
    private final Casting casting = mock(Casting.class);
    private final Items items = mock(Items.class);

    private final Castle castle = mock(Castle.class);
    private final Siege siege = mock(Siege.class);
    private final Clan clan = mock(Clan.class);
    private final Door gate = mock(Door.class);

    private final ChangedSetting<ManorSettings> manorSettings = ChangedSetting.of(GameSettings.MANOR, "enabled=true");
    private final ChangedSetting<SevenSignsSettings> sevenSignsSettings =
            ChangedSetting.of(GameSettings.SEVEN_SIGNS, new String[0]);
    private final MockedStatic<SkillData> skills = mockStatic(SkillData.class);
    private ScriptPlay play;
    private PlayerPlay links;
    private Player lord;
    private Merchant chamberlain;

    private static Skill buff() {
        final Skill skill = mock(Skill.class);
        when(skill.getMpConsume()).thenReturn(BUFF_COST);
        return skill;
    }

    @BeforeEach
    void faceTheChamberlainOfGiran() {
        final SkillData skillData = mock(SkillData.class);
        when(skillData.getSkill(anyInt(), anyInt())).thenReturn(BUFF);
        skills.when(SkillData::getInstance).thenReturn(skillData);

        final CastleChamberlain script =
                new CastleChamberlain(payments, war, contracts, sevenSigns, manor, shops, teleports, casting, items);
        play = new ScriptPlay(script);
        links = new PlayerPlay(script);
        when(castle.getSiege()).thenReturn(siege);
        when(castle.getOwnerId()).thenReturn(CLAN_ID);
        when(castle.getOwner()).thenReturn(clan);
        when(castle.getDoor(anyInt())).thenReturn(gate);
        when(clan.getName()).thenReturn("Dawnguard");
        when(clan.getLeaderName()).thenReturn("Ariel");
        when(contracts.answerOf(anyInt())).thenReturn(Answer.NONE);
        when(payments.termsOf(anyInt())).thenAnswer(call -> termsOf(call.getArgument(0)));
        lord = play.player();
        when(lord.getClan()).thenReturn(clan);
        when(lord.getClanId()).thenReturn(CLAN_ID);
        when(lord.hasAccess(any())).thenReturn(true);
        standIn(GIRAN);
    }

    private void standIn(int castleId) {
        when(castle.getResidenceId()).thenReturn(castleId);
        final int npcId = CHAMBERLAINS.get(castleId);
        final NpcTemplate template = play.npc(npcId).getTemplate();
        chamberlain = mock(Merchant.class);
        when(chamberlain.getId()).thenReturn(npcId);
        when(chamberlain.getObjectId()).thenReturn(npcId);
        when(chamberlain.getTemplate()).thenReturn(template);
        when(chamberlain.getCastle()).thenReturn(castle);
        when(chamberlain.isMyLord(lord)).thenReturn(true);
    }

    private static RentTerms termsOf(int function) {
        return RentTerms.builder()
                .of("test")
                .days(function + 1)
                .levels(IntStream.of(1, 2, 5, 8, 40, 45, 50, 300, 400)
                        .boxed()
                        .collect(Collectors.toMap(
                                level -> level, level -> new RentTerms.Level(level * 10 + function, Set.of()))))
                .build();
    }

    @AfterEach
    void close() {
        play.close();
        skills.close();
        sevenSignsSettings.close();
        manorSettings.close();
    }

    private void click(String link) {
        play.click(lord, chamberlain, link);
    }

    private void type(String link, String input) {
        links.click(lord, chamberlain, link, input);
    }

    private void assertPage(String page) {
        assertThat(play.pagesOf(lord)).containsExactly(page);
    }

    private void assertNoPage() {
        assertThat(play.pagesOf(lord)).isEmpty();
    }

    private void assertFilled(String page, String text, String expected, Runnable action) {
        play.write(page, text);
        action.run();
        assertThat(onlyPage()).isEqualTo("<html><body>" + expected + "</body></html>");
    }

    private String onlyPage() {
        final ArgumentCaptor<HtmlDialog> dialog = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(lord).showHtml(dialog.capture());
        return dialog.getValue().getHtml();
    }

    private void loseTheCastle() {
        when(castle.getOwnerId()).thenReturn(CLAN_ID + 1);
        when(chamberlain.isMyLord(lord)).thenReturn(false);
    }

    private void onlyRight(ClanAccess right) {
        when(lord.hasAccess(any())).thenAnswer(call -> call.getArgument(0) == right);
    }

    private CastleFunction rent(int function, int level) {
        final CastleFunction rented = mock(CastleFunction.class);
        when(rented.getLevel()).thenReturn(level);
        when(castle.getFunction(function)).thenReturn(rented);
        return rented;
    }

    private void assertNothingDone() {
        verifyNoInteractions(shops, teleports, casting);
        verify(payments, never()).reinforce(any(), any(), any(), anyInt(), any());
        verify(payments, never()).layTrap(any(), any(), anyInt(), anyInt());
        verify(payments, never()).deposit(any(), any(), anyLong());
        verify(payments, never()).withdraw(any(), any(), anyLong());
        verify(payments, never()).rent(any(), any(), anyInt(), anyInt());
        verify(payments, never()).buyCertificates(any(), any());
        verify(items, never()).give(any(), anyInt(), anyLong());
        verify(castle, never()).setTaxPercent(anyInt());
        verify(castle, never()).openCloseDoor(any(), anyInt(), anyBoolean());
        verify(castle, never()).banishForeigners();
        verify(siege, never()).listRegisterClan(any());
    }

    @Nested
    class WhoMay {
        @ParameterizedTest(name = "holds the castle: {0}, game master: {1}: {2}")
        @CsvSource({
            "true, false, chamberlain-01.html",
            "false, false, chamberlain-04.html",
            "false, true, chamberlain-01.html"
        })
        void firstTalk_shouldKnowALord(boolean holds, boolean gameMaster, String page) {
            if (!holds) {
                loseTheCastle();
            }
            when(lord.isGM()).thenReturn(gameMaster);

            play.firstTalk(lord, chamberlain);

            assertPage(page);
        }

        @Test
        void firstTalk_shouldTakeNobodyWithoutAClanForALord_whenNobodyHoldsTheCastle() {
            when(castle.getOwnerId()).thenReturn(0);
            when(lord.getClan()).thenReturn(null);
            when(lord.getClanId()).thenReturn(0);

            play.firstTalk(lord, chamberlain);

            assertPage("chamberlain-04.html");
        }

        @ParameterizedTest
        @ValueSource(
                strings = {MAIN, "manor-help-01.html", "manor-help-02.html", "manor-help-03.html", "manor-help-04.html"
                })
        void page_shouldOpenForEverybody(String page) {
            loseTheCastle();

            click(page);

            assertPage(page);
        }

        static Stream<Arguments> linksWithARight() {
            return Map.of(
                            ClanAccess.CASTLE_MANAGE_FUNCTIONS,
                            List.of(
                                    "siege_functions",
                                    "manage_doors",
                                    "manage_doors 1 " + GATE_OF_GIRAN,
                                    "upgrade_doors 1 2 " + GATE_OF_GIRAN,
                                    "upgrade_doors_confirm 1 2 " + GATE_OF_GIRAN,
                                    "manage_trap",
                                    "manage_trap 0",
                                    "upgrade_trap 0 1",
                                    "upgrade_trap_confirm 0 1",
                                    "additional_functions",
                                    "recovery",
                                    "other",
                                    "HP 300",
                                    "BF 0",
                                    "set_func 2 300",
                                    "set_func 2 0"),
                            ClanAccess.CASTLE_OPEN_DOOR,
                            List.of("doors", "operate_door 1 " + GATE_OF_GIRAN, "operate_door 0 23220008"),
                            ClanAccess.CASTLE_BANISH,
                            List.of("banish_foreigner_show", "banish_foreigner"),
                            ClanAccess.CASTLE_VAULT,
                            List.of("set_tax", "manage_vault", "deposit", "withdraw"),
                            ClanAccess.CASTLE_FUNCTIONS,
                            List.of("functions", "teleport", "goto 10", "buffer", "cast_buff 0"),
                            ClanAccess.CASTLE_SIEGE,
                            List.of("list_siege_clans", "list_territory_clans"),
                            ClanAccess.CASTLE_MANOR,
                            List.of("manor"))
                    .entrySet()
                    .stream()
                    .flatMap(rights -> rights.getValue().stream().map(link -> Arguments.of(link, rights.getKey())));
        }

        @ParameterizedTest(name = "{0}: {1}")
        @MethodSource("linksWithARight")
        void link_shouldRefuse_withoutItsRight(String link, ClanAccess right) {
            when(lord.hasAccess(any())).thenAnswer(call -> call.getArgument(0) != right);
            click(link);
            when(lord.isGM()).thenReturn(true);
            click(link);

            assertThat(play.pagesOf(lord)).containsExactly(NOT_FOR_YOU, NOT_FOR_YOU);
            assertNothingDone();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("linksWithARight")
        void link_shouldRefuse_whoDoesNotHoldTheCastle(String link) {
            loseTheCastle();

            click(link);

            assertPage(NOT_FOR_YOU);
            assertNothingDone();
        }

        @ParameterizedTest(name = "{0}: {1}")
        @MethodSource("linksWithARight")
        void link_shouldServe_withItsRightAlone(String link, ClanAccess right) {
            onlyRight(right);

            try (MockedStatic<TerritoryWarShown> _ = mockStatic(TerritoryWarShown.class)) {
                click(link);
            }

            assertThat(play.pagesOf(lord)).doesNotContain(NOT_FOR_YOU);
        }

        @ParameterizedTest
        @ValueSource(strings = {"manage_functions", "manage_tax"})
        void link_shouldRefuse_whoIsNoLordAtAll(String link) {
            loseTheCastle();

            click(link);

            assertPage(NOT_FOR_YOU);
        }

        @ParameterizedTest
        @ValueSource(strings = {"receive_report", "fort_status", "give_crown", "manors_cert", "manors_cert_confirm"})
        void link_shouldAnswerTheLordInPersonOnly(String link) {
            when(chamberlain.isMyLord(lord)).thenReturn(false);
            when(lord.isGM()).thenReturn(true);

            click(link);

            assertPage(NOT_FOR_YOU);
            assertNothingDone();
        }
    }

    @Nested
    class Fights {
        @ParameterizedTest
        @ValueSource(
                strings = {
                    "siege_functions",
                    "upgrade_doors_confirm 1 2 " + GATE_OF_GIRAN,
                    "upgrade_trap_confirm 1 2",
                    "doors",
                    "operate_door 1 " + GATE_OF_GIRAN,
                    "operate_door 0 " + GATE_OF_GIRAN,
                    "banish_foreigner_show",
                    "banish_foreigner"
                })
        void link_shouldWait_whileTheCastleIsFoughtOver(String link) {
            when(war.isFoughtOver(castle)).thenReturn(true);

            click(link);

            assertPage(NOT_NOW);
            assertNothingDone();
        }

        @ParameterizedTest
        @CsvSource({
            "receive_report, chamberlain-07.html",
            "manage_functions, chamberlain-08.html",
            "manage_tax, chamberlain-08.html",
            "set_tax, chamberlain-08.html",
            "give_crown, chamberlain-08.html",
            "manors_cert, chamberlain-08.html",
            "manors_cert_confirm, chamberlain-08.html"
        })
        void link_shouldWait_duringTheSiege(String link, String page) {
            when(siege.isInProgress()).thenReturn(true);

            click(link);

            assertPage(page);
            assertNothingDone();
        }

        @Test
        void giveCrown_shouldTellEverybodyOfTheSiege() {
            when(siege.isInProgress()).thenReturn(true);
            loseTheCastle();

            click("give_crown");

            assertPage(NOT_NOW);
        }

        @Test
        void manageFunctions_shouldOpen_inAWarOfTheTerritories() {
            when(war.isFoughtOver(castle)).thenReturn(true);

            click("manage_functions");

            assertPage("chamberlain-23.html");
        }
    }

    @Nested
    class Report {
        @ParameterizedTest(name = "period {0}: {1}")
        @CsvSource({
            SevenSigns.PERIOD_COMP_RECRUITING + ", 1000509",
            SevenSigns.PERIOD_COMPETITION + ", 1000507",
            SevenSigns.PERIOD_COMP_RESULTS + ", 1000508",
            SevenSigns.PERIOD_SEAL_VALIDATION + ", 1000508"
        })
        void receiveReport_shouldTellOfTheCastleAndTheSevenSigns(int period, String line) {
            when(sevenSigns.getCurrentPeriod()).thenReturn(period);
            when(sevenSigns.getSealOwner(SevenSigns.SEAL_AVARICE)).thenReturn(SevenSigns.CABAL_DAWN);
            when(sevenSigns.getSealOwner(SevenSigns.SEAL_GNOSIS)).thenReturn(SevenSigns.CABAL_DUSK);
            when(sevenSigns.getSealOwner(SevenSigns.SEAL_STRIFE)).thenReturn(SevenSigns.CABAL_NULL);

            assertFilled(
                    "chamberlain-02.html",
                    "%clanleadername% %clanname% %castlename% %ss_event% %ss_avarice% %ss_gnosis% %ss_strife%",
                    "Ariel Dawnguard 1001003 " + line + " 1000511 1000510 1000512",
                    () -> click("receive_report"));
        }

        @Test
        void fortStatus_shouldTellWhatEachFortressHasSaid() {
            standIn(GLUDIO);
            when(contracts.answerOf(101)).thenReturn(Answer.SIGNED);
            when(contracts.answerOf(102)).thenReturn(Answer.REFUSED);
            when(contracts.answerOf(113)).thenReturn(Answer.SIGNED);

            assertFilled(
                    "chamberlain-28.html",
                    "%list%",
                    fortress(101, 1300133, 1300124)
                            + fortress(102, 1300133, 1300122)
                            + fortress(112, 1300134, 1300123)
                            + fortress(113, 1300134, 1300124),
                    () -> click("fort_status"));
        }

        private static String fortress(int id, int kind, int answer) {
            return "<fstring>1300" + id + "</fstring> (<fstring>" + kind
                    + "</fstring>) : <font color=\"00FFFF\"><fstring>" + answer + "</fstring></font><br>";
        }

        static Stream<Arguments> fortressesByCastle() {
            return Stream.of(
                    Arguments.of(1, List.of(101, 102, 112, 113)),
                    Arguments.of(2, List.of(103, 112, 114, 115)),
                    Arguments.of(3, List.of(104, 114, 116, 118, 119)),
                    Arguments.of(4, List.of(105, 113, 115, 116, 117)),
                    Arguments.of(5, List.of(106, 107, 117, 118)),
                    Arguments.of(6, List.of(108, 119)),
                    Arguments.of(7, List.of(109, 117, 120)),
                    Arguments.of(8, List.of(110, 120, 121)),
                    Arguments.of(9, List.of(111, 121)));
        }

        @ParameterizedTest(name = "castle {0}: {1}")
        @MethodSource("fortressesByCastle")
        void fortStatus_shouldNameTheFortressesOfTheCastle(int castleId, List<Integer> fortresses) {
            standIn(castleId);

            assertFilled(
                    "chamberlain-28.html",
                    "%list%",
                    fortresses.stream()
                            .map(id -> fortress(id, id < 112 ? 1300133 : 1300134, 1300123))
                            .collect(Collectors.joining()),
                    () -> click("fort_status"));
        }

        @Test
        void listSiegeClans_shouldOpenTheRegistration() {
            try (MockedStatic<NpcServices> services = mockStatic(NpcServices.class)) {
                click("list_siege_clans");

                services.verify(() -> NpcServices.open(lord, NpcService.SIEGE_REGISTRATION, chamberlain));
            }
            verify(siege).listRegisterClan(lord);
            assertNoPage();
        }

        @Test
        void listTerritoryClans_shouldOpenTheRegistration() {
            final TerritoryWarShown shown = TerritoryWarShown.builder()
                    .territoryId(83)
                    .territories(List.of())
                    .build();
            try (MockedStatic<NpcServices> services = mockStatic(NpcServices.class);
                    MockedStatic<TerritoryWarShown> window = mockStatic(TerritoryWarShown.class)) {
                window.when(() -> TerritoryWarShown.of(GIRAN, lord)).thenReturn(shown);

                click("list_territory_clans");

                services.verify(() -> NpcServices.open(lord, NpcService.TERRITORY_WAR_REGISTRATION, chamberlain));
            }
            verify(lord).tell(shown);
            assertNoPage();
        }
    }

    @Nested
    class SiegeFunctions {
        @ParameterizedTest(name = "castle {0}, signed {1}, results of the Seven Signs {2}: {3}")
        @CsvSource({
            "1, 101, true, chamberlain-12.html",
            "1, 102, true, chamberlain-12.html",
            "1, 112, true, chamberlain-27.html",
            "3, 104, false, chamberlain-26.html",
            "3, 114, false, chamberlain-27.html"
        })
        void siegeFunctions_shouldNeedAContractOfAnOwnFortress(int castleId, int signed, boolean results, String page) {
            standIn(castleId);
            when(contracts.answerOf(anyInt())).thenReturn(Answer.REFUSED);
            when(contracts.answerOf(signed)).thenReturn(Answer.SIGNED);
            when(sevenSigns.isCompResultsPeriod()).thenReturn(results);

            click("siege_functions");

            assertPage(page);
        }

        @Test
        void manageDoors_shouldOfferTheGroupsOfTheCastle() {
            click("manage_doors");

            assertPage("35184-du.html");
        }

        @Test
        void manageDoors_shouldOfferTheLevels_forAGroup() {
            assertFilled(
                    "chamberlain-13.html",
                    "%type% 2%doors%",
                    "2 2 23220005 23220006",
                    () -> click("manage_doors 2 23220005 23220006"));
        }

        @Test
        void upgradeDoors_shouldNameThePrice() {
            when(payments.priceOf(CastlePart.WALL, 5)).thenReturn(1_234L);

            assertFilled(
                    "chamberlain-14.html",
                    "%gate_price% %event%",
                    "1234 3 5 23220003 23220004",
                    () -> click("upgrade_doors 3 5 23220003 23220004"));
        }

        @ParameterizedTest(name = "{0} {1} {2}, paid: {4}")
        @CsvSource({
            "1, 2, 20160002 20160001, OUTER_DOOR, true, chamberlain-16.html",
            "2, 3, 20160006, INNER_DOOR, true, chamberlain-16.html",
            "3, 5, 20160009, WALL, false, chamberlain-09.html"
        })
        void upgradeDoorsConfirm_shouldReinforceTheGroup(
                int number, int level, String doors, CastlePart part, boolean paid, String page) {
            standIn(RUNE);
            final List<Integer> group = numbers(doors);
            when(gate.getHpRatio()).thenReturn(level - 1);
            when(payments.reinforce(lord, castle, part, level, group)).thenReturn(paid);

            click("upgrade_doors_confirm " + number + " " + level + " " + doors);

            verify(payments).reinforce(lord, castle, part, level, group);
            assertPage(page);
        }

        @ParameterizedTest
        @ValueSource(ints = {3, 5})
        void upgradeDoorsConfirm_shouldSellNothing_whenTheDoorIsAsStrong(int present) {
            when(gate.getHpRatio()).thenReturn(present);

            assertFilled(
                    "chamberlain-15.html",
                    "%doorlevel%",
                    String.valueOf(present),
                    () -> click("upgrade_doors_confirm 1 3 " + GATE_OF_GIRAN));
            assertNothingDone();
        }

        @Test
        void upgradeDoorsConfirm_shouldDoNothing_withoutTheFirstDoor() {
            when(castle.getDoor(23220001)).thenReturn(null);

            click("upgrade_doors_confirm 1 3 " + GATE_OF_GIRAN);

            assertNoPage();
            assertNothingDone();
        }

        @Test
        void manageTrap_shouldOfferTheTowersOfTheCastle() {
            click("manage_trap");

            assertPage("35184-tu.html");
        }

        @ParameterizedTest(name = "castle {0}: {1}")
        @CsvSource({GIRAN + ", chamberlain-17.html", ADEN + ", chamberlain-17a.html"})
        void manageTrap_shouldOfferMoreLevelsInAden(int castleId, String page) {
            standIn(castleId);

            assertFilled(page, "%trapIndex%", "1", () -> click("manage_trap 1"));
        }

        @Test
        void upgradeTrap_shouldNameThePrice() {
            when(payments.priceOf(CastlePart.TRAP, 4)).thenReturn(1_234L);

            assertFilled(
                    "chamberlain-18.html",
                    "%trapIndex% %level% %dmgzone_price%",
                    "1 4 1234",
                    () -> click("upgrade_trap 1 4"));
        }

        @ParameterizedTest(name = "paid: {0}")
        @CsvSource({"true, chamberlain-20.html", "false, chamberlain-09.html"})
        void upgradeTrapConfirm_shouldLayTheTrap(boolean paid, String page) {
            when(castle.getTrapUpgradeLevel(1)).thenReturn(2);
            when(payments.layTrap(lord, castle, 1, 3)).thenReturn(paid);

            click("upgrade_trap_confirm 1 3");

            verify(payments).layTrap(lord, castle, 1, 3);
            assertPage(page);
        }

        @Test
        void upgradeTrapConfirm_shouldSellNothing_whenTheTrapIsAsStrong() {
            when(castle.getTrapUpgradeLevel(1)).thenReturn(3);

            assertFilled("chamberlain-19.html", "%dmglevel%", "3", () -> click("upgrade_trap_confirm 1 3"));
            assertNothingDone();
        }
    }

    private static List<Integer> numbers(String doors) {
        return Stream.of(doors.split(" ")).map(Integer::valueOf).toList();
    }

    @Nested
    class Gates {
        @Test
        void doors_shouldShowTheGatesOfTheCastle() {
            click("doors");

            assertPage("35184-d.html");
        }

        @ParameterizedTest(name = "{0} {1}")
        @CsvSource({
            "1, 23220005 23220006, true, chamberlain-05.html",
            "0, 23220005 23220006, false, chamberlain-06.html",
            "0, 23220008, false, chamberlain-06.html"
        })
        void operateDoor_shouldMoveEachDoorOfTheGroup(int number, String doors, boolean open, String page) {
            click("operate_door " + number + " " + doors);

            final ArgumentCaptor<Integer> moved = ArgumentCaptor.forClass(Integer.class);
            verify(castle, atLeast(1)).openCloseDoor(any(), moved.capture(), anyBoolean());
            assertThat(moved.getAllValues()).isEqualTo(numbers(doors));
            numbers(doors).forEach(door -> verify(castle).openCloseDoor(lord, door, open));
            assertPage(page);
        }

        @Test
        void banishForeignerShow_shouldAskFirst() {
            click("banish_foreigner_show");

            assertPage("chamberlain-10.html");
            assertNothingDone();
        }

        @Test
        void banishForeigner_shouldClearTheCastle() {
            click("banish_foreigner");

            assertPage("chamberlain-11.html");
            verify(castle).banishForeigners();
        }
    }

    @Nested
    class Tax {
        @ParameterizedTest(name = "the Seal of Strife belongs to {0}: {1}")
        @CsvSource({SevenSigns.CABAL_NULL + ", 15", SevenSigns.CABAL_DUSK + ", 5", SevenSigns.CABAL_DAWN + ", 25"})
        void tax_shouldBeLimitedByTheHolderOfTheSeal(int cabal, int limit) {
            when(sevenSigns.getSealOwner(SevenSigns.SEAL_STRIFE)).thenReturn(cabal);
            when(castle.getTaxPercent()).thenReturn(7);

            assertFilled(
                    "castlesettaxrate.html",
                    "%tax_rate%% %next_tax_rate%% %tax_limit%%",
                    "7% 0% " + limit + "%",
                    () -> click("manage_tax"));

            type("set_tax", String.valueOf(limit + 1));
            verify(castle, never()).setTaxPercent(anyInt());
            type("set_tax", String.valueOf(limit));
            verify(castle).setTaxPercent(limit);
        }

        @Test
        void manageTax_shouldOnlyTellTheRate_withoutTheRight() {
            onlyRight(ClanAccess.CASTLE_FUNCTIONS);
            when(castle.getTaxPercent()).thenReturn(7);

            assertFilled("chamberlain-03.html", "%tax_rate% %next_tax_rate%", "7 0", () -> click("manage_tax"));
        }

        @ParameterizedTest(name = "typed {0}: {1}")
        @CsvSource({"10, 10", ", 0", "0, 0", "10 99, 10"})
        void setTax_shouldTakeTheFirstWord(String typed, int rate) {
            assertFilled(
                    "castleaftersettaxrate.html",
                    "%next_tax_rate%",
                    String.valueOf(rate),
                    () -> type("set_tax", typed));
            verify(castle).setTaxPercent(rate);
        }

        @ParameterizedTest
        @ValueSource(strings = {"-1", "16", "99999999999", "much"})
        void setTax_shouldAnswerWithTheRange_whenTheRateIsOutOfIt(String typed) {
            assertFilled("castletoohightaxrate.html", "%tax_limit%", "15", () -> type("set_tax", typed));
            verify(castle, never()).setTaxPercent(anyInt());
        }
    }

    @Nested
    class Vault {
        @ParameterizedTest(name = "manor {0}: {1}")
        @CsvSource(
                delimiter = '|',
                value = {"true | 4,200", "false | 0"})
        void manageVault_shouldTellTheIncome(boolean enabled, String seeds) {
            manorSettings.to("enabled=" + enabled);
            when(castle.getTreasury()).thenReturn(1_234_567L);
            when(manor.getSeedProduction(GIRAN, false))
                    .thenReturn(List.of(
                            new SeedProduction(1, 60, 100, 100),
                            new SeedProduction(2, 50, 1_000, 50),
                            new SeedProduction(3, 0, 20, 10)));

            assertFilled(
                    "castlemanagevault.html",
                    "%tax_income% %tax_income_reserved% %seed_income%",
                    "1,234,567 0 " + seeds,
                    () -> click("manage_vault"));
        }

        @ParameterizedTest(name = "typed {0}: {1}")
        @CsvSource({"500, 500", ", 0", "-500, -500", "99999999999999999999, 0", "much, 0", "10 99, 10"})
        void vault_shouldTakeTheFirstWord(String typed, long amount) {
            when(payments.withdraw(any(), any(), anyLong())).thenReturn(true);

            type("deposit", typed);
            type("withdraw", typed);

            verify(payments).deposit(lord, castle, amount);
            verify(payments).withdraw(lord, castle, amount);
            assertThat(play.pagesOf(lord)).containsExactly(MAIN, MAIN);
        }

        @Test
        void withdraw_shouldTellWhatTheVaultHolds_whenItIsLess() {
            when(castle.getTreasury()).thenReturn(4_000L);

            assertFilled(
                    "castlenotenoughbalance.html",
                    "%tax_income% %withdraw_amount%",
                    "4,000 5,000",
                    () -> type("withdraw", "5000"));
        }
    }

    @Nested
    class RentedFunctions {
        private static String placesOf(String word) {
            return "%WDepth% %WCost% %WExpire% %WReset%".replace("W", word);
        }

        @Test
        void additionalFunctions_shouldOpen() {
            click("additional_functions");

            assertPage("castletdecomanage.html");
        }

        static Stream<Arguments> functions() {
            return Stream.of(
                    Arguments.of("TP", 1, List.of(1, 2), 9, "other", "castledeco-AE01.html"),
                    Arguments.of("HP", 2, List.of(300, 400), 10, "recovery", "castledeco-AR01.html"),
                    Arguments.of("MP", 3, List.of(40, 50), 10, "recovery", "castledeco-AR01.html"),
                    Arguments.of("XP", 4, List.of(45, 50), 10, "recovery", "castledeco-AR01.html"),
                    Arguments.of("BF", 5, List.of(5, 8), 9, "other", "castledeco-AE01.html"));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("functions")
        void menu_shouldTellWhatIsRented(
                String word, int function, List<Integer> levels, int line, String link, String page) {
            final ZonedDateTime end = WorldLoopExtension.callInPass(() -> ZonedDateTime.of(
                    2026, 3, 9, 0, 30, 0, 0, ClockBridge.wallClock().getZone()));
            final CastleFunction rented = rent(function, levels.getFirst());
            when(rented.getLease()).thenReturn(65_000);
            when(rented.getRate()).thenReturn(Duration.ofDays(7).toMillis());
            when(rented.getEndTime()).thenReturn(end.toInstant().toEpochMilli());

            assertFilled(
                    page,
                    placesOf(word),
                    "<fstring p1=\"" + levels.getFirst() + "\">" + line + "</fstring>"
                            + " <fstring p1=\"65000\" p2=\"7\">6</fstring>"
                            + " <fstring p1=\"9\" p2=\"3\" p3=\"2026\">5</fstring>"
                            + " [<a action=\"bypass -h Script CastleChamberlain " + word + " 0\">Deactivate</a>]",
                    () -> click(link));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("functions")
        void menu_shouldTellWhatIsNotRented(
                String word, int function, List<Integer> levels, int line, String link, String page) {
            assertFilled(page, placesOf(word), "<fstring>4</fstring>  <fstring>4</fstring> ", () -> click(link));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("functions")
        void offer_shouldNameTheFeeOfEachLevel(String word, int function, List<Integer> levels, int line) {
            play.write("castledeco-0" + function + ".html", "%AgitDecoCost% %AgitDecoEffect% %AgitDecoSubmit%");
            for (int level : levels) {
                clearInvocations(lord);

                click(word + " " + level);

                assertThat(onlyPage())
                        .isEqualTo("<html><body><fstring p1=\"" + (level * 10 + function) + "\" p2=\"" + (function + 1)
                                + "\">6</fstring> <fstring p1=\"" + level + "\">" + line + "</fstring> " + function
                                + " " + level + "</body></html>");
            }
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("functions")
        void offer_shouldSayThatTheLevelIsSet(String word, int function, List<Integer> levels, int line) {
            rent(function, levels.getFirst());

            assertFilled(
                    "castledecoalreadyset.html",
                    "%AgitDecoEffect%",
                    "<fstring p1=\"" + levels.getFirst() + "\">" + line + "</fstring>",
                    () -> click(word + " " + levels.getFirst()));
            click(word + " " + levels.getLast());
            assertThat(play.pagesOf(lord)).endsWith("castledeco-0" + function + ".html");
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("functions")
        void offer_shouldAskBeforeItEndsTheRent(String word, int function) {
            assertFilled(
                    "castleresetdeco.html", "%AgitDecoSubmit%", String.valueOf(function), () -> click(word + " 0"));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("functions")
        void setFunc_shouldRentEachLevel_withoutAPage(String word, int function, List<Integer> levels) {
            when(payments.rent(any(), any(), anyInt(), anyInt())).thenReturn(true);

            Stream.concat(Stream.of(0), levels.stream()).forEach(level -> {
                click("set_func " + function + " " + level);
                verify(payments).rent(lord, castle, function, level);
            });

            assertNoPage();
        }

        @Test
        void setFunc_shouldSayThatTheAdenaIsMissing() {
            click("set_func 2 300");

            assertPage(NOT_ENOUGH_ADENA);
        }

        @Test
        void functions_shouldTellTheLevels() {
            rent(Castle.FUNC_RESTORE_HP, 300);
            rent(Castle.FUNC_RESTORE_EXP, 45);

            assertFilled(
                    "castledecofunction.html", "%HPDepth% %MPDepth% %XPDepth%", "300 0 45", () -> click("functions"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"teleport", "goto 10", "buffer", "cast_buff 0"})
        void link_shouldSayThatTheFunctionIsNotRented(String link) {
            click(link);

            assertPage("castlefuncdisabled.html");
            assertNothingDone();
        }

        @ParameterizedTest
        @ValueSource(ints = {1, 2})
        void teleport_shouldShowThePlacesOfTheLevel(int level) {
            rent(Castle.FUNC_TELEPORT, level);

            click("teleport");

            assertPage("35184-t" + level + ".html");
        }

        @Test
        void goto_shouldSendToThePlacesOfTheRentedLevelOnly() {
            rent(Castle.FUNC_TELEPORT, 2);

            click("goto 13");
            verifyNoInteractions(teleports);
            click("goto 29");

            verify(teleports).send(chamberlain, lord, TeleportType.OTHER.name(), 9);
            assertNoPage();
        }

        @ParameterizedTest
        @ValueSource(ints = {5, 8})
        void buffer_shouldShowTheBuffsOfTheLevel(int level) {
            rent(Castle.FUNC_SUPPORT, level);
            when(chamberlain.getCurrentMp()).thenReturn(1_234.9);

            assertFilled("castlebuff-0" + level + ".html", "%MPLeft%", "1234", () -> click("buffer"));
        }

        @ParameterizedTest(name = "level {0}")
        @CsvSource({
            "5, 4342-2 4343-3 4344-3 4346-4 4345-3 4347-2 4349-1 4350-1 4348-2 4351-2 4352-1 4353-2 4358-1 4354-1",
            "8, 4342-2 4343-3 4344-3 4346-4 4345-3 4347-6 4349-2 4350-4 4348-6 4351-6 4352-2 4353-6 4358-3 4354-4"
                    + " 4355-1 4356-1 4357-1 4359-1 4360-1"
        })
        void castBuff_shouldGiveWhatThePageOfTheLevelLists(int level, String buffs) {
            rent(Castle.FUNC_SUPPORT, level);
            when(chamberlain.getCurrentMp()).thenReturn(1_000.0);

            IntStream.range(0, 28).forEach(index -> click("cast_buff " + index));

            final ArgumentCaptor<SkillHolder> cast = ArgumentCaptor.forClass(SkillHolder.class);
            verify(casting, atLeast(1)).cast(any(), any(), cast.capture());
            assertThat(cast.getAllValues())
                    .extracting(buff -> buff.getSkillId() + "-" + buff.getSkillLevel())
                    .containsExactly(buffs.split(" "));
            assertThat(play.pagesOf(lord)).hasSameSizeAs(cast.getAllValues()).containsOnly("castleafterbuff.html");
        }

        @Test
        void castBuff_shouldTellTheMpThatIsLeft() {
            rent(Castle.FUNC_SUPPORT, 5);
            when(chamberlain.getCurrentMp()).thenReturn(BUFF_COST + 1.0, 1.0);

            assertFilled("castleafterbuff.html", "%MPLeft%", "1", () -> click("cast_buff 0"));
            verify(casting).cast(chamberlain, lord, new SkillHolder(4342, 2));
        }

        @Test
        void castBuff_shouldNeedMoreMpThanItCosts() {
            rent(Castle.FUNC_SUPPORT, 5);
            when(chamberlain.getCurrentMp()).thenReturn((double) BUFF_COST);

            assertFilled("castlenotenoughmp.html", "%MPLeft%", String.valueOf(BUFF_COST), () -> click("cast_buff 0"));
            verifyNoInteractions(casting);
        }
    }

    @Nested
    class Goods {
        @Test
        void products_shouldNameTheShopOfTheChamberlain() {
            assertFilled("chamberlain-22.html", "%npcId%", "35184", () -> click("products"));
        }

        @Test
        void products_shouldRefuse_whomTheShopDoesNotAdmit() {
            onlyRight(ClanAccess.CASTLE_VAULT);

            click("products");

            assertPage(NOT_FOR_YOU);
        }

        @ParameterizedTest(name = "admitted: {0}")
        @ValueSource(booleans = {true, false})
        void buy_shouldOpenTheShop(boolean admitted) {
            when(shops.open(chamberlain, lord, 351_841, ShopTerms.CASTLE)).thenReturn(admitted);

            click("buy 351841");

            verify(shops).open(chamberlain, lord, 351_841, ShopTerms.CASTLE);
            assertThat(play.pagesOf(lord)).isEqualTo(admitted ? List.of() : List.of(NOT_FOR_YOU));
        }

        @Test
        void giveCrown_shouldGiveOne() {
            assertFilled(
                    "chamberlain-25.html", "%owner_name% %feud_name%", "Player 1001003", () -> click("give_crown"));
            verify(items).give(lord, CROWN, 1);
        }

        @Test
        void giveCrown_shouldGiveNoSecondOne() {
            when(items.has(lord, CROWN)).thenReturn(true);

            click("give_crown");

            assertPage("chamberlain-24.html");
            assertNothingDone();
        }
    }

    @Nested
    class Certificates {
        @BeforeEach
        void competeForDawn() {
            when(sevenSigns.getPlayerCabal(anyInt())).thenReturn(SevenSigns.CABAL_DAWN);
            when(sevenSigns.isCompetitionPeriod()).thenReturn(true);
        }

        @Test
        void manorsCert_shouldTellHowManyAreLeft() {
            when(castle.getTicketBuyCount()).thenReturn(29);

            assertFilled(
                    "ssq_selldawnticket.html",
                    "%DawnTicketLeft% %DawnTicketBundle% %DawnTicketPrice%",
                    "10 10 10000",
                    () -> click("manors_cert"));
        }

        @ParameterizedTest(name = "paid: {0}")
        @ValueSource(booleans = {true, false})
        void manorsCertConfirm_shouldSellABundle(boolean paid) {
            when(payments.buyCertificates(lord, castle)).thenReturn(paid);

            click("manors_cert_confirm");

            verify(payments).buyCertificates(lord, castle);
            assertThat(play.pagesOf(lord)).isEqualTo(paid ? List.of() : List.of(NOT_ENOUGH_ADENA));
        }

        @ParameterizedTest
        @ValueSource(strings = {"manors_cert", "manors_cert_confirm"})
        void certificates_shouldRunOut(String link) {
            when(castle.getTicketBuyCount()).thenReturn(30);

            click(link);

            assertPage("ssq_notenoughticket.html");
            assertNothingDone();
        }

        @ParameterizedTest(name = "{0}, cabal {1}, competition {2}")
        @CsvSource({
            "manors_cert, " + SevenSigns.CABAL_DUSK + ", true",
            "manors_cert, " + SevenSigns.CABAL_DAWN + ", false",
            "manors_cert_confirm, " + SevenSigns.CABAL_NULL + ", true",
            "manors_cert_confirm, " + SevenSigns.CABAL_DAWN + ", false"
        })
        void certificates_shouldBeForDawnDuringTheCompetition(String link, int cabal, boolean competition) {
            when(sevenSigns.getPlayerCabal(anyInt())).thenReturn(cabal);
            when(sevenSigns.isCompetitionPeriod()).thenReturn(competition);
            when(castle.getTicketBuyCount()).thenReturn(30);

            click(link);

            assertPage("ssq_notdawnorevent.html");
            assertNothingDone();
        }
    }

    @Nested
    class Manor {
        private static final int OF_THE_NPC = -1;
        private static final int OTHER_CASTLE = 5;

        private final MockedStatic<CastleManorManager> manors = mockStatic(CastleManorManager.class);

        @BeforeEach
        void plant() {
            manors.when(CastleManorManager::getInstance).thenReturn(manor);
            final Seed seed = mock(Seed.class);
            when(manor.getSeed(anyInt())).thenReturn(seed);
            when(manor.getSeedByCrop(anyInt())).thenReturn(seed);
            when(manor.getCrops()).thenReturn(List.of(seed));
            when(manor.getSeedsForCastle(GIRAN)).thenReturn(Set.of(seed));
            when(manor.getSeedProduction(GIRAN, false)).thenReturn(List.of(new SeedProduction(1, 10, 100, 1_000)));
            when(manor.getSeedProduction(GIRAN, true)).thenReturn(List.of(new SeedProduction(1, 20, 100, 1_000)));
            when(manor.getCropProcure(GIRAN, false)).thenReturn(List.of(new CropProcure(1, 30, 1, 1_000, 100)));
            when(manor.getCropProcure(GIRAN, true)).thenReturn(List.of(new CropProcure(1, 40, 1, 1_000, 100)));
        }

        @AfterEach
        void closeTheManors() {
            manors.close();
        }

        @Test
        void manor_shouldOpen() {
            click("manor");

            assertPage("manor.html");
        }

        @Test
        void manor_shouldTellEverybodyThatItIsOff() {
            manorSettings.to("enabled=false");
            loseTheCastle();

            click("manor");

            verify(lord).tell(ScriptText.MANOR_DISABLED);
            assertNoPage();
        }

        static Stream<Arguments> windows() {
            return Stream.of(
                    window("seeds now", 3, OF_THE_NPC, () -> SeedProductionShown.of(GIRAN, false, true)),
                    window("seeds now by the castle", 3, GIRAN, () -> SeedProductionShown.of(GIRAN, false, true)),
                    window("crops now", 4, OF_THE_NPC, () -> CropProcurementShown.of(GIRAN, false, true)),
                    window("basics", 5, OF_THE_NPC, () -> ManorBasicsShown.of(true)),
                    window("plan of the seeds", 7, OF_THE_NPC, () -> SeedPlanShown.of(GIRAN)),
                    window("plan of the crops", 8, OF_THE_NPC, () -> CropPlanShown.of(GIRAN)),
                    window("plan of the seeds is always its own", 7, OTHER_CASTLE, () -> SeedPlanShown.of(GIRAN)),
                    window("plan of the crops is always its own", 8, OTHER_CASTLE, () -> CropPlanShown.of(GIRAN)));
        }

        private static Arguments window(String name, int number, int target, Supplier<ViewEvent> expected) {
            return argumentSet(name, number, target, expected);
        }

        @ParameterizedTest
        @MethodSource("windows")
        void menu_shouldShowTheChosenWindow(int number, int target, Supplier<ViewEvent> expected) {
            choose(number, target, false);

            assertShown(expected);
        }

        private void assertShown(Supplier<ViewEvent> expected) {
            final ViewEvent window = WorldLoopExtension.callInPass(expected::get);
            verify(lord).tell(window);
        }

        @Test
        void menu_shouldShowTheNextPeriod_onceItIsApproved() {
            when(manor.isManorApproved()).thenReturn(true);

            choose(3, OF_THE_NPC, true);
            choose(4, OF_THE_NPC, true);

            assertShown(() -> SeedProductionShown.of(GIRAN, true, true));
            assertShown(() -> CropProcurementShown.of(GIRAN, true, true));
        }

        @ParameterizedTest
        @ValueSource(ints = {7, 8})
        void menu_shouldRefuseANewPlan_onceTheManorIsApproved(int number) {
            when(manor.isManorApproved()).thenReturn(true);

            choose(number, OF_THE_NPC, false);

            verify(lord).tell(MessageKey.A_MANOR_CANNOT_BE_SET_UP_BETWEEN_4_30_AM_AND_8_PM);
            verify(lord, never()).tell(any(ViewEvent.class));
        }

        @ParameterizedTest
        @ValueSource(ints = {3, 4, 5, 7, 8})
        void menu_shouldOnlyTellOfTheMaintenance_whileItLasts(int number) {
            when(manor.isUnderMaintenance()).thenReturn(true);

            choose(number, OF_THE_NPC, false);

            verify(lord).tell(MessageKey.THE_MANOR_SYSTEM_IS_CURRENTLY_UNDER_MAINTENANCE);
            verify(lord, never()).tell(any(ViewEvent.class));
        }

        @ParameterizedTest
        @ValueSource(ints = {0, 1, 2, 6, 9})
        void menu_shouldDoNothing_forANumberItDoesNotKnow(int number) {
            choose(number, OF_THE_NPC, false);

            verify(lord, never()).tell(any(ViewEvent.class));
        }

        @Test
        void menu_shouldAnswerNobodyElse() {
            loseTheCastle();
            when(manor.isUnderMaintenance()).thenReturn(true);

            choose(3, OF_THE_NPC, false);

            verify(lord, never()).tell(any(MessageKey.class));
            verify(lord, never()).tell(any(ViewEvent.class));
        }

        @ParameterizedTest
        @ValueSource(ints = {3, 4, 5, 7, 8})
        void menu_shouldDoNothing_withoutTheRightOfTheManor(int number) {
            when(lord.hasAccess(any())).thenAnswer(call -> call.getArgument(0) != ClanAccess.CASTLE_MANOR);

            choose(number, OF_THE_NPC, false);

            verify(lord, never()).tell(any(ViewEvent.class));
        }

        private void choose(int number, int target, boolean nextPeriod) {
            final OnNpcManorBypass chosen = OnNpcManorBypass.builder()
                    .player(lord)
                    .target(chamberlain)
                    .request(number)
                    .manorId(target)
                    .nextPeriod(nextPeriod)
                    .build();
            WorldLoopExtension.runInPass(() -> chamberlain
                    .getTemplate()
                    .getListeners(EventType.ON_NPC_MANOR_BYPASS)
                    .forEach(listener -> listener.executeEvent(chosen, null)));
            // Fails when the handler has failed.
            play.pass(Duration.ZERO);
        }
    }

    @Nested
    class Pages {
        private static final Path FOLDER = Path.of("data/scripts/ai/others/CastleChamberlain");
        private static final Pattern LINK =
                Pattern.compile("\"bypass (?:-h )?Script CastleChamberlain ([^\"$]+)(\\$\\w+)?\"");
        private static final Pattern NAME = Pattern.compile("<!--(.+)-->");
        private static final Pattern PAGE_OF_ONE_CASTLE = Pattern.compile("(\\d+)-.*");

        private final Set<String> seen = new TreeSet<>();
        private String typed;

        static Stream<Integer> castles() {
            return CHAMBERLAINS.keySet().stream().sorted();
        }

        @ParameterizedTest(name = "castle {0}")
        @MethodSource("castles")
        void everyLinkOfEveryPage_shouldBeAnswered(int castleId) throws IOException {
            standIn(castleId);
            final Set<String> pages = writeThePages(castleId);

            beRichInPeace();
            followAllLinks();
            bePoorWithTheLowerLevels();
            followAllLinks();
            beRichWithTheHigherLevels();
            followAllLinks();
            haveEverythingReinforced();
            followAllLinks();
            when(siege.isInProgress()).thenReturn(true);
            when(war.isFoughtOver(castle)).thenReturn(true);
            followAllLinks();
            when(siege.isInProgress()).thenReturn(false);
            when(lord.hasAccess(any())).thenReturn(false);
            followAllLinks();
            loseTheCastle();
            followAllLinks();

            assertThat(seen).isEqualTo(pages);
        }

        private Set<String> writeThePages(int castleId) throws IOException {
            final Set<String> pages = new TreeSet<>();
            try (Stream<Path> files = Files.list(FOLDER)) {
                for (Path file : files.toList()) {
                    final String name = file.getFileName().toString();
                    play.write(name, Files.readString(file) + "<!--" + name + "-->");
                    final Matcher own = PAGE_OF_ONE_CASTLE.matcher(name);
                    if (!own.matches() || own.group(1).equals(String.valueOf(CHAMBERLAINS.get(castleId)))) {
                        pages.add(name);
                    }
                }
            }
            pages.remove(castleId == ADEN ? "chamberlain-17.html" : "chamberlain-17a.html");
            return pages;
        }

        private void beRichInPeace() {
            typed = "5";
            answerEveryPayment(true);
            when(contracts.answerOf(anyInt())).thenReturn(Answer.SIGNED);
            when(sevenSigns.isCompResultsPeriod()).thenReturn(true);
            when(sevenSigns.isCompetitionPeriod()).thenReturn(true);
            when(sevenSigns.getPlayerCabal(anyInt())).thenReturn(SevenSigns.CABAL_DAWN);
        }

        private void bePoorWithTheLowerLevels() {
            typed = "99";
            answerEveryPayment(false);
            rentAll(1, 300, 40, 45, 5);
            when(items.has(lord, CROWN)).thenReturn(true);
            when(castle.getTicketBuyCount()).thenReturn(Integer.MAX_VALUE);
            when(contracts.answerOf(anyInt())).thenReturn(Answer.NONE);
        }

        private void beRichWithTheHigherLevels() {
            answerEveryPayment(true);
            rentAll(2, 400, 50, 50, 8);
            when(chamberlain.getCurrentMp()).thenReturn(1_000.0);
            when(contracts.answerOf(anyInt())).thenReturn(Answer.SIGNED);
            when(sevenSigns.isCompResultsPeriod()).thenReturn(false);
            when(sevenSigns.isCompetitionPeriod()).thenReturn(false);
        }

        private void haveEverythingReinforced() {
            when(sevenSigns.isCompResultsPeriod()).thenReturn(true);
            when(gate.getHpRatio()).thenReturn(5);
            when(castle.getTrapUpgradeLevel(anyInt())).thenReturn(4);
        }

        private void answerEveryPayment(boolean paid) {
            when(payments.reinforce(any(), any(), any(), anyInt(), any())).thenReturn(paid);
            when(payments.layTrap(any(), any(), anyInt(), anyInt())).thenReturn(paid);
            when(payments.withdraw(any(), any(), anyLong())).thenReturn(paid);
            when(payments.rent(any(), any(), anyInt(), anyInt())).thenReturn(paid);
            when(payments.buyCertificates(any(), any())).thenReturn(paid);
            when(shops.open(any(), any(), anyInt(), any())).thenReturn(paid);
        }

        private void rentAll(int teleport, int hp, int mp, int exp, int support) {
            rent(Castle.FUNC_TELEPORT, teleport);
            rent(Castle.FUNC_RESTORE_HP, hp);
            rent(Castle.FUNC_RESTORE_MP, mp);
            rent(Castle.FUNC_RESTORE_EXP, exp);
            rent(Castle.FUNC_SUPPORT, support);
        }

        private void followAllLinks() {
            clearInvocations(lord);
            play.firstTalk(lord, chamberlain);
            final Deque<String> waiting = new ArrayDeque<>();
            final Set<String> known = new HashSet<>();
            readPages(waiting, known);
            // Still open from before when the castle is lost.
            if (known.add(MAIN)) {
                waiting.add(MAIN);
            }

            try (MockedStatic<NpcServices> _ = mockStatic(NpcServices.class);
                    MockedStatic<TerritoryWarShown> _ = mockStatic(TerritoryWarShown.class)) {
                while (!waiting.isEmpty()) {
                    final String link = waiting.remove();
                    clearInvocations(lord, shops);

                    type(link, link.matches("set_tax|deposit|withdraw") ? typed : null);

                    // A handled link touches the player or the shop; an unknown one does neither.
                    assertThat(Stream.of(lord, shops).flatMap(mock -> mockingDetails(mock).getInvocations().stream()))
                            .as("answer to the link %s", link)
                            .isNotEmpty();
                    readPages(waiting, known);
                }
            }
        }

        private void readPages(Deque<String> waiting, Set<String> known) {
            final ArgumentCaptor<HtmlDialog> dialogs = ArgumentCaptor.forClass(HtmlDialog.class);
            verify(lord, atLeast(0)).showHtml(dialogs.capture());
            for (HtmlDialog dialog : dialogs.getAllValues()) {
                final String page = dialog.getHtml();
                assertThat(page).as("every place is filled").doesNotContainPattern("%\\w+%");
                final Matcher name = NAME.matcher(page);
                assertThat(name.find()).as("the page exists: %s", page).isTrue();
                seen.add(name.group(1));
                LINK.matcher(page)
                        .results()
                        .map(link -> link.group(1).trim())
                        .filter(known::add)
                        .forEach(waiting::add);
            }
        }
    }
}
