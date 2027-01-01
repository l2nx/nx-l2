/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.ClassMaster;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.data.xml.CategoryData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.html.view.TutorialClosed;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.view.TutorialMarkShown;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.script.PlayerPlay;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.skill.ClassSkills;
import app.l2nx.highfive.subclass.ClassMasterServices;
import app.l2nx.highfive.subclass.ClassMasterTerms;
import app.l2nx.highfive.subclass.ClassMasterTerms.Offer;
import app.l2nx.highfive.world.spawn.Spawns;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClassMasterTest {
    private static final int MR_CAT = 31756;
    private static final int MISS_QUEEN = 31757;
    private static final int MARK = 1001;

    private static final String WELCOME = "test_server_helper001.html";
    private static final String OPTIONS = "cc_options.html";
    private static final SoundPlayed FANFARE = new SoundPlayed("ItemSound.quest_fanfare_2");

    private static final List<CategoryType> GROUPS = List.of(
            CategoryType.FIRST_CLASS_GROUP,
            CategoryType.SECOND_CLASS_GROUP,
            CategoryType.THIRD_CLASS_GROUP,
            CategoryType.FOURTH_CLASS_GROUP);
    private static final String ALL_ON =
            "classChangeEnabled=\"true\" spawnClassMasters=\"true\" showPopupWindow=\"true\"";
    private static final String COST = "<conditions><item id=\"57\" count=\"3000\"/></conditions>";
    private static final String REWARD = "<rewards><item id=\"6622\" count=\"2\"/></rewards>";
    private static final String FREE_FOR_ALL = offer(
            "Free",
            "FIRST_CLASS_GROUP</category><category>SECOND_CLASS_GROUP</category><category>THIRD_CLASS_GROUP</category>"
                    + "<category>FOURTH_CLASS_GROUP",
            "");
    private static final String FREE_FOR_THE_FIRST = offer("Free", "FIRST_CLASS_GROUP", "");
    private static final String PAID_BY_THE_SECOND = offer("Paid", "SECOND_CLASS_GROUP", COST);

    private final ClassMasterServices services = mock(ClassMasterServices.class);
    private final Spawns spawns = mock(Spawns.class);
    private final MockedStatic<CategoryData> categories = mockStatic(CategoryData.class);
    private ClassMasterTerms terms;
    private ScriptPlay play;
    private PlayerPlay players;
    private Player player;

    @BeforeEach
    void offerTheTransferForFree() {
        when(services.transfer(any(), anyInt(), any())).thenReturn(true);
        when(services.classNameOf(PlayerClass.GLADIATOR.getId())).thenReturn("Gladiator");
        when(services.classNameOf(PlayerClass.DUELIST.getId())).thenReturn("Duelist");
        when(services.itemNameOf(57)).thenReturn("Adena");
        when(services.itemNameOf(6622)).thenReturn("Book of Giants");
        final CategoryData groups = mock(CategoryData.class);
        when(groups.isInCategory(any(), anyInt()))
                .thenAnswer(call -> GROUPS.indexOf(call.<CategoryType>getArgument(0))
                        == PlayerClass.getPlayerClass(call.getArgument(1)).level());
        categories.when(CategoryData::getInstance).thenReturn(groups);
        load(ALL_ON, FREE_FOR_ALL);
    }

    @AfterEach
    void close() {
        categories.close();
        play.close();
    }

    private static String offer(String name, String groups, String rest) {
        return "<classChangeOption name=\"%s\"><appliesTo><category>%s</category></appliesTo>%s</classChangeOption>"
                .formatted(name, groups, rest);
    }

    private void load(String settings, String offers) {
        if (play != null) {
            play.close();
        }
        terms = termsOf("<list><classMaster %s>%s</classMaster></list>".formatted(settings, offers));
        final ClassMaster script = madeWithEveryItemKnown();
        play = new ScriptPlay(script);
        players = new PlayerPlay(play, script);
        player = play.player();
    }

    private ClassMaster madeWithEveryItemKnown() {
        final ItemData items = mock(ItemData.class);
        when(items.getTemplate(anyInt())).thenReturn(mock(ItemTemplate.class));
        try (MockedStatic<ItemData> bridge = mockStatic(ItemData.class)) {
            bridge.when(ItemData::getInstance).thenReturn(items);
            return new ClassMaster(terms, services, spawns);
        }
    }

    private static ClassMasterTerms termsOf(String content) {
        return new ClassMasterTerms() {
            @Override
            public void load() {
                try {
                    parseDocument(
                            DocumentBuilderFactory.newInstance()
                                    .newDocumentBuilder()
                                    .parse(new InputSource(new StringReader(content))),
                            null);
                } catch (IOException | ParserConfigurationException | SAXException e) {
                    throw new IllegalStateException(e);
                }
            }
        };
    }

    private void become(PlayerClass playerClass, int level) {
        when(player.getPlayerClass()).thenReturn(playerClass);
        when(player.getLevel()).thenReturn(level);
    }

    private void click(String event) {
        play.click(player, MR_CAT, event);
    }

    private void verifyTransferredTo(PlayerClass wanted, Offer offer) {
        verify(services).transfer(player, wanted.getId(), offer);
        verify(player).tell(FANFARE);
        assertThat(play.pagesOf(player)).containsExactly("test_server_helper021.html");
    }

    private void verifyNothingHappened() {
        verifyNotTransferred();
        assertThat(play.pagesOf(player)).isEmpty();
    }

    private void verifyNotTransferred() {
        verify(services, never()).transfer(any(), anyInt(), any());
        verify(player, never()).tell(FANFARE);
    }

    private HtmlDialog onlyPage() {
        final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(player).showHtml(page.capture());
        return page.getValue();
    }

    @Nested
    class Start {
        @Test
        void start_shouldPlaceBothMastersInTheTowns() {
            play.start();

            verify(spawns, times(26)).spawn(eq(MR_CAT), any());
            verify(spawns, times(26)).spawn(eq(MISS_QUEEN), any());
            verify(spawns).spawn(MR_CAT, new Location(83076, 147912, -3467, 32000));
            verify(spawns).spawn(MISS_QUEEN, new Location(83082, 147845, -3467, 32000));
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "classChangeEnabled=\"false\" spawnClassMasters=\"true\"",
                    "classChangeEnabled=\"true\" spawnClassMasters=\"false\""
                })
        void start_shouldPlaceNobody_whenTheFileSaysSo(String settings) {
            load(settings, FREE_FOR_ALL);

            play.start();

            verifyNoInteractions(spawns);
        }
    }

    @Nested
    class Off {
        @BeforeEach
        void turnOff() {
            load("classChangeEnabled=\"false\" spawnClassMasters=\"true\" showPopupWindow=\"true\"", FREE_FOR_ALL);
            become(PlayerClass.GLADIATOR, 80);
            when(player.isClanLeader()).thenReturn(true);
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "setnoble",
                    "firstclass",
                    "secondclass",
                    "thirdclass",
                    "setclass 88",
                    "clanlevel",
                    "clanlevelup",
                    "learnskills",
                    WELCOME
                })
        void link_shouldDoNothing(String event) {
            try (MockedStatic<ClassSkills> skills = mockStatic(ClassSkills.class)) {
                click(event);

                skills.verifyNoInteractions();
            }
            verifyNoInteractions(services);
            assertThat(play.pagesOf(player)).isEmpty();
        }

        @Test
        void firstTalk_shouldWelcomeAllTheSame() {
            play.firstTalk(player, play.npc(MISS_QUEEN));

            assertThat(play.pagesOf(player)).containsExactly(WELCOME);
        }
    }

    @Nested
    class Welcome {
        @ParameterizedTest
        @ValueSource(ints = {MR_CAT, MISS_QUEEN})
        void welcome_shouldOpenByTheTalkAndByTheWayBack(int master) {
            play.firstTalk(player, play.npc(master));
            play.click(player, master, WELCOME);

            assertThat(play.pagesOf(player)).containsExactly(WELCOME, WELCOME);
        }
    }

    @Nested
    class SetNoble {
        @ParameterizedTest(name = "noble {0}, level {1}")
        @CsvSource({
            "true, 80, test_server_helper025b.html, 0",
            "true, 74, test_server_helper025b.html, 0",
            "false, 74, test_server_helper025a.html, 0",
            "false, 75, test_server_helper025.html, 1"
        })
        void setNoble_shouldNeedLevel75(boolean noble, int level, String page, int made) {
            when(player.getLevel()).thenReturn(level);

            try (MockedStatic<Ranks> ranks = mockStatic(Ranks.class)) {
                ranks.when(() -> Ranks.isNoble(player)).thenReturn(noble);
                click("setnoble");
            }

            verify(services, times(made)).makeNoble(player);
            assertThat(play.pagesOf(player)).containsExactly(page);
        }
    }

    @Nested
    class ChoiceOfAClass {
        private static final Path PAGES = Path.of("data/scripts/ai/others/ClassMaster");
        private static final Pattern CHOICE = Pattern.compile("Script ClassMaster setclass (\\d+)\"");

        static Stream<PlayerClass> firstGroup() {
            return Arrays.stream(PlayerClass.values()).filter(playerClass -> playerClass.level() == 0);
        }

        static Stream<PlayerClass> firstAndSecondGroup() {
            return Arrays.stream(PlayerClass.values()).filter(playerClass -> playerClass.level() <= 1);
        }

        @ParameterizedTest(name = "{0}: {1} of level {2}")
        @CsvSource({
            "firstclass, FIGHTER, 19, test_server_helper027.html",
            "firstclass, WARRIOR, 20, test_server_helper028.html",
            "firstclass, GLADIATOR, 40, test_server_helper010.html",
            "firstclass, DUELIST, 76, test_server_helper011.html",
            "secondclass, FIGHTER, 39, test_server_helper023.html",
            "secondclass, WARRIOR, 39, test_server_helper023.html",
            "secondclass, GLADIATOR, 40, test_server_helper010.html",
            "secondclass, DUELIST, 76, test_server_helper011.html"
        })
        void choice_shouldBeRefused(String event, PlayerClass playerClass, int level, String page) {
            become(playerClass, level);

            click(event);

            assertThat(play.pagesOf(player)).containsExactly(page);
        }

        @ParameterizedTest
        @MethodSource("firstGroup")
        void firstClass_shouldOfferTheClassesThatGrowOutOfTheOwn(PlayerClass playerClass) throws IOException {
            become(playerClass, 20);

            click("firstclass");

            assertOffersEachOf(playerClass, 1);
        }

        @ParameterizedTest
        @MethodSource("firstAndSecondGroup")
        void secondClass_shouldOfferTheClassesThatGrowOutOfTheOwn(PlayerClass playerClass) throws IOException {
            become(playerClass, 40);

            click("secondclass");

            assertOffersEachOf(playerClass, 2);
        }

        /** The Inspector is a subclass only, so no page offers it. */
        private void assertOffersEachOf(PlayerClass playerClass, int group) throws IOException {
            final String page =
                    Files.readString(PAGES.resolve(play.pagesOf(player).getFirst()));
            assertThat(CHOICE.matcher(page).results().map(link -> Integer.valueOf(link.group(1))))
                    .containsExactlyInAnyOrderElementsOf(Arrays.stream(PlayerClass.values())
                            .filter(other -> (other.level() == group)
                                    && other.childOf(playerClass)
                                    && (other != PlayerClass.INSPECTOR))
                            .map(PlayerClass::getId)
                            .toList());
        }
    }

    @Nested
    class SetClass {
        @ParameterizedTest(name = "{0} of level {1} to {2}: {3}")
        @CsvSource({
            "FIGHTER, 80, FIGHTER, false",
            "FIGHTER, 80, WARRIOR, true",
            "FIGHTER, 80, GLADIATOR, true",
            "FIGHTER, 80, DUELIST, false",
            "WARRIOR, 80, FIGHTER, false",
            "WARRIOR, 80, WARRIOR, false",
            "WARRIOR, 80, GLADIATOR, true",
            "WARRIOR, 80, DUELIST, false",
            "GLADIATOR, 80, FIGHTER, false",
            "GLADIATOR, 80, WARRIOR, false",
            "GLADIATOR, 80, GLADIATOR, false",
            "GLADIATOR, 80, DUELIST, true",
            "DUELIST, 80, FIGHTER, false",
            "DUELIST, 80, WARRIOR, false",
            "DUELIST, 80, GLADIATOR, false",
            "DUELIST, 80, DUELIST, false",
            "FIGHTER, 19, WARRIOR, false",
            "FIGHTER, 20, WARRIOR, true",
            "FIGHTER, 39, WARRIOR, true",
            "FIGHTER, 39, GLADIATOR, false",
            "FIGHTER, 40, GLADIATOR, true",
            "WARRIOR, 39, GLADIATOR, false",
            "WARRIOR, 40, GLADIATOR, true",
            "GLADIATOR, 75, DUELIST, false",
            "GLADIATOR, 76, DUELIST, true",
            "FIGHTER, 80, WIZARD, false",
            "FIGHTER, 80, SORCERER, false",
            "WARRIOR, 80, PALADIN, false",
            "GLADIATOR, 80, DREADNOUGHT, false"
        })
        void setClass_shouldAskForGroupLevelAndTree(
                PlayerClass playerClass, int level, PlayerClass wanted, boolean allowed) {
            become(playerClass, level);

            click("setclass " + wanted.getId());

            if (allowed) {
                verifyTransferredTo(wanted, null);
            } else {
                verifyNothingHappened();
            }
        }

        @Test
        void setClass_shouldDoNothing_whenNoOfferIsForThePlayer() {
            load(ALL_ON, FREE_FOR_THE_FIRST);
            become(PlayerClass.WARRIOR, 40);

            click("setclass 2");

            verifyNothingHappened();
        }

        @Test
        void setClass_shouldTakeTheChosenOffer() {
            load(ALL_ON, FREE_FOR_THE_FIRST + PAID_BY_THE_SECOND);
            become(PlayerClass.WARRIOR, 40);

            click("setclass 2 1");

            verifyTransferredTo(PlayerClass.GLADIATOR, terms.getOffers().getLast());
        }

        @Test
        void setClass_shouldDoNothing_whenTheChosenOfferIsForAnotherGroup() {
            load(ALL_ON, FREE_FOR_THE_FIRST + PAID_BY_THE_SECOND);
            become(PlayerClass.WARRIOR, 40);

            click("setclass 2 0");

            verifyNothingHappened();
        }

        @Test
        void setClass_shouldShowTheOfferForTheSecondTransfer_toAStartingClass() {
            load(ALL_ON, FREE_FOR_THE_FIRST + PAID_BY_THE_SECOND);
            play.write(OPTIONS, "%name% %options%");
            become(PlayerClass.FIGHTER, 40);

            click("setclass 2");

            verifyNotTransferred();
            assertThat(onlyPage().getHtml()).contains("setclass 2 1\"").doesNotContain("setclass 2 0\"");
        }

        @Test
        void setClass_shouldGoByTheOfferForTheSecondTransfer_fromAStartingClass() {
            load(ALL_ON, FREE_FOR_THE_FIRST + PAID_BY_THE_SECOND);
            become(PlayerClass.FIGHTER, 40);

            click("setclass 2 0");
            verifyNothingHappened();

            click("setclass 2 1");
            verifyTransferredTo(PlayerClass.GLADIATOR, terms.getOffers().getLast());
        }

        @Test
        void setClass_shouldTellOfTheMissingCost() {
            load(ALL_ON, PAID_BY_THE_SECOND);
            when(services.transfer(any(), anyInt(), any())).thenReturn(false);
            become(PlayerClass.WARRIOR, 40);

            click("setclass 2 0");

            verify(player).tell(ScriptText.NOT_ENOUGH_ITEMS);
            verify(player, never()).tell(FANFARE);
            assertThat(play.pagesOf(player)).isEmpty();
        }

        @Test
        void setClass_shouldPassNoOffer_whenTheOnlyOneHasJustRewards() {
            load(ALL_ON, offer("Gift", "SECOND_CLASS_GROUP", REWARD));
            become(PlayerClass.WARRIOR, 40);

            click("setclass 2");

            verifyTransferredTo(PlayerClass.GLADIATOR, null);
        }
    }

    @Nested
    class ThirdClass {
        @ParameterizedTest(name = "{0} of level {1}")
        @CsvSource({
            "FIGHTER, 80, test_server_helper024.html",
            "WARRIOR, 80, test_server_helper024.html",
            "GLADIATOR, 75, test_server_helper024.html",
            "DUELIST, 80, test_server_helper011.html"
        })
        void thirdClass_shouldRefuse(PlayerClass playerClass, int level, String page) {
            become(playerClass, level);

            click("thirdclass");

            verifyNotTransferred();
            assertThat(play.pagesOf(player)).containsExactly(page);
        }

        @Test
        void thirdClass_shouldTakeTheFirstOfferForThePlayer() {
            load(ALL_ON, FREE_FOR_THE_FIRST + offer("Gift", "THIRD_CLASS_GROUP", REWARD) + FREE_FOR_ALL);
            become(PlayerClass.GLADIATOR, 76);

            click("thirdclass");

            verifyTransferredTo(PlayerClass.DUELIST, terms.getOffers().get(1));
        }

        @Test
        void thirdClass_shouldGoWithoutAnOffer() {
            load(ALL_ON, FREE_FOR_THE_FIRST);
            become(PlayerClass.GLADIATOR, 76);

            click("thirdclass");

            verifyTransferredTo(PlayerClass.DUELIST, null);
        }

        @Test
        void thirdClass_shouldLetThePlayerChoose_whenAnOfferHasACost() {
            load(ALL_ON, offer("Paid", "THIRD_CLASS_GROUP", COST));
            play.write(OPTIONS, "%name% %options%");
            become(PlayerClass.GLADIATOR, 76);

            click("thirdclass");

            verifyNotTransferred();
            assertThat(onlyPage().getHtml()).contains("Duelist ").contains("ClassMaster setclass 88 0\"");
        }
    }

    @Nested
    class Options {
        private static final String LINE =
                "<tr><td><img src=L2UI_CT1.ChatBalloon_DF_TopCenter width=276 height=1 /></td></tr>";

        private String optionsOf(String offers) {
            load(ALL_ON, offers);
            play.write(OPTIONS, "%name% %options%");
            become(PlayerClass.WARRIOR, 40);

            click("setclass 2");

            verifyNotTransferred();
            return onlyPage().getHtml();
        }

        private static String textOf(String html) {
            return html.replaceAll("<[^>]*>", "");
        }

        @Test
        void options_shouldShowCostAndRewards_ofTheOffersForThePlayer() {
            assertThat(optionsOf(FREE_FOR_THE_FIRST + offer("Paid", "SECOND_CLASS_GROUP", REWARD + COST)))
                    .isEqualTo("<html><body>Gladiator " + LINE
                            + "<tr><td><table bgcolor=3f3f3f width=100%>"
                            + "<tr><td align=center>"
                            + "<a action=\"bypass -h Script ClassMaster setclass 2 1\">Paid:</a></td></tr>"
                            + "<tr><td><table width=276>"
                            + "<tr><td>Requirements:</td></tr>"
                            + "<tr><td><font color=\"LEVEL\">3000</font></td><td>Adena</td><td width=30></td></tr>"
                            + "<tr><td>Rewards:</td></tr>"
                            + "<tr><td><font color=\"LEVEL\">2</font></td><td>Book of Giants</td><td width=30></td></tr>"
                            + "</table></td></tr></table></td></tr>" + LINE + "</body></html>");
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(
                delimiter = '|',
                value = {
                    "<rewards/> | none",
                    "<rewards><setNoble/></rewards> | Noblesse status.",
                    "<rewards><setHero/></rewards> | Hero status.",
                    "<rewards><setHero/><setNoble/></rewards> | Noblesse status.Hero status.",
                    "<rewards><setHero/><item id=\"6622\"/></rewards> | 1Book of GiantsHero status."
                })
        void options_shouldNameTheRewards(String rewards, String shown) {
            assertThat(textOf(optionsOf(offer("Paid", "SECOND_CLASS_GROUP", rewards + COST))))
                    .endsWith("Rewards:" + shown);
        }

        @Test
        void options_shouldCallAnOfferWithoutACostFree() {
            assertThat(textOf(optionsOf(offer("Quick", "SECOND_CLASS_GROUP", "") + PAID_BY_THE_SECOND)))
                    .isEqualTo("Gladiator Quick:Requirements:FreeRewards:none"
                            + "Paid:Requirements:3000AdenaRewards:none");
        }

        @Test
        void options_shouldShowNothingForAMissingName() {
            assertThat(optionsOf(PAID_BY_THE_SECOND.replace(" name=\"Paid\"", "")))
                    .contains("setclass 2 0\">:</a>")
                    .doesNotContain("null");
        }
    }

    @Nested
    class ClanLevel {
        @ParameterizedTest(name = "leads the clan: {0}")
        @CsvSource({"true, test_server_helper022.html", "false, pl014.html"})
        void clanLevel_shouldBeForTheLeader(boolean leads, String page) {
            when(player.isClanLeader()).thenReturn(leads);

            click("clanlevel");

            assertThat(play.pagesOf(player)).containsExactly(page);
        }

        @ParameterizedTest(name = "leads the clan: {0}, its level {1}")
        @CsvSource({
            "false, 5, pl014.html, 0",
            "true, 9, test_server_helper022c.html, 1",
            "true, 10, test_server_helper022a.html, 0"
        })
        void clanLevelUp_shouldRaiseTheClanOfTheLeaderUpTo10(boolean leads, int level, String page, int raised) {
            final Clan clan = mock(Clan.class);
            when(clan.getLevel()).thenReturn(level);
            when(player.getClan()).thenReturn(clan);
            when(player.isClanLeader()).thenReturn(leads);

            click("clanlevelup");

            verify(services, times(raised)).raiseClan(clan);
            assertThat(play.pagesOf(player)).containsExactly(page);
        }
    }

    @Nested
    class LearnSkills {
        @Test
        void learnSkills_shouldTeachAll_withoutAPage() {
            try (MockedStatic<ClassSkills> skills = mockStatic(ClassSkills.class)) {
                click("learnskills");

                skills.verify(() -> ClassSkills.learnAll(player, true, true, true));
            }
            assertThat(play.pagesOf(player)).isEmpty();
        }
    }

    @Nested
    class Reminder {
        enum Occasion {
            ENTRY(PlayerPlay::enter),
            LEVEL(PlayerPlay::changeLevel),
            TRANSFER(PlayerPlay::transferClass);

            private final BiConsumer<PlayerPlay, Player> happens;

            Occasion(BiConsumer<PlayerPlay, Player> happens) {
                this.happens = happens;
            }
        }

        @ParameterizedTest
        @EnumSource
        void mark_shouldBeShown(Occasion occasion) {
            become(PlayerClass.FIGHTER, 20);

            occasion.happens.accept(players, player);

            verify(player).tell(new TutorialMarkShown(MARK));
        }

        @ParameterizedTest(name = "{0} of level {1}: {2}")
        @CsvSource({
            "FIGHTER, 20, test_server_helper026a.html",
            "FIGHTER, 40, test_server_helper026a.html",
            "WARRIOR, 40, test_server_helper012a.html",
            "GLADIATOR, 76, qm_thirdclass.html"
        })
        void mark_shouldOpenThePageOfTheGroup(PlayerClass playerClass, int level, String page) {
            become(playerClass, level);

            players.enter(player);
            players.pressMark(player, MARK);

            verify(player).tell(new TutorialMarkShown(MARK));
            assertThat(play.pagesOf(player)).containsExactly(page);
            assertThat(onlyPage().getNpcHandle()).isZero();
        }

        @ParameterizedTest(name = "{0} of level {1}")
        @CsvSource({"FIGHTER, 19", "WARRIOR, 39", "GLADIATOR, 75", "DUELIST, 85"})
        void mark_shouldNotCome_beforeTheLevelOfTheGroup(PlayerClass playerClass, int level) {
            become(playerClass, level);

            verifyNoMark();
        }

        @Test
        void mark_shouldNotCome_whenNoOfferIsForThePlayer() {
            load(ALL_ON, FREE_FOR_THE_FIRST);
            become(PlayerClass.WARRIOR, 40);

            verifyNoMark();
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "classChangeEnabled=\"true\" showPopupWindow=\"false\"",
                    "classChangeEnabled=\"false\" showPopupWindow=\"true\""
                })
        void mark_shouldNotCome_whenTheFileSaysSo(String settings) {
            load(settings, FREE_FOR_ALL);
            become(PlayerClass.FIGHTER, 20);

            verifyNoMark();
        }

        private void verifyNoMark() {
            players.enter(player);
            players.pressMark(player, MARK);

            verify(player, never()).tell(any(TutorialMarkShown.class));
            assertThat(play.pagesOf(player)).isEmpty();
        }
    }

    @Nested
    class PageOfTheMark {
        @ParameterizedTest(name = "{0} by {2}")
        @CsvSource({
            "WARRIOR, GLADIATOR, setclass 2, false",
            "WARRIOR, GLADIATOR, setclass 2 0, true",
            "GLADIATOR, DUELIST, thirdclass, true"
        })
        void link_shouldCloseTheTutorial_andTransferWithoutAnNpc(
                PlayerClass playerClass, PlayerClass wanted, String event, boolean withTheOffer) {
            become(playerClass, 80);

            players.click(player, event);

            verify(player.getPort()).emit(TutorialClosed.INSTANCE);
            verifyTransferredTo(wanted, withTheOffer ? terms.getOffers().getFirst() : null);
            assertThat(onlyPage().getNpcHandle()).isZero();
        }

        @Test
        void link_shouldShowTheOptionsWithoutAnNpc() {
            load(ALL_ON, PAID_BY_THE_SECOND);
            become(PlayerClass.WARRIOR, 40);

            players.click(player, "setclass 2");

            assertThat(play.pagesOf(player)).containsExactly(OPTIONS);
            assertThat(onlyPage().getNpcHandle()).isZero();
        }

        @Test
        void link_shouldLeaveTheTutorialOpen_onThePageOfAMaster() {
            become(PlayerClass.WARRIOR, 40);

            click("setclass 2");

            verify(player.getPort(), never()).emit(TutorialClosed.INSTANCE);
        }
    }
}
