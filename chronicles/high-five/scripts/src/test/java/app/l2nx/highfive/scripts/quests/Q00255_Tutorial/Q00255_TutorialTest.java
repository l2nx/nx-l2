/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00255_Tutorial;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.html.HtmlActionScope;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.html.TutorialLinkFollowed;
import app.l2nx.highfive.html.view.HtmlDialogShown;
import app.l2nx.highfive.html.view.TutorialClosed;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.loot.ItemPickedUp;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.message.view.VoicePlayed;
import app.l2nx.highfive.movement.PlayerSatDown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.TutorialEventReported;
import app.l2nx.highfive.quest.TutorialSettings;
import app.l2nx.highfive.quest.view.QuestMarked;
import app.l2nx.highfive.quest.view.TutorialEventsAwaited;
import app.l2nx.highfive.quest.view.TutorialMarkShown;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.PlayerPlay;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.SwingWatch;
import app.l2nx.highfive.scripts.quests.Q00234_FatesWhisper.Q00234_FatesWhisper;
import app.l2nx.highfive.territory.TerritoryWars;
import app.l2nx.highfive.world.movement.Movements;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

/**
 * What one player is told, as text: {@code window} is a page of the tutorial window, {@code page} one of an NPC, {@code arrow} a place on the map,
 * {@code journal} a mark that opens the quest of the log,
 * {@code awaits} what the client is asked to report: what a newcomer begins with, and what is added to it or taken away.
 */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00255_TutorialTest {
    private static final Path FOLDER = Path.of("data/scripts/quests/Q00255_Tutorial");
    private static final Pattern LINK = Pattern.compile("action=\"(?:bypass -h )?([^\"]+)\"");

    private static final int EVERYTHING = 0x7F6F_FF00;
    private static final int GREMLIN = 18342;
    private static final int GEMSTONE = 6353;
    private static final int ADENA = 57;
    private static final int GUIDE_BOOK = 5588;
    private static final int SOULSHOT = 5789;
    private static final int SPIRITSHOT = 5790;
    private static final int MAX_HP = 200;

    private static final Duration FIRST_PAGE = Duration.ofSeconds(5);
    private static final Duration HALF_A_MINUTE = Duration.ofSeconds(30);
    private static final Duration A_MINUTE = Duration.ofMinutes(1);

    private final Bag bag = new Bag();
    private final Quests quests = mock(Quests.class);
    private final Movements movements = mock(Movements.class);
    private final Drops drops = mock(Drops.class);
    private final TerritoryWars wars = mock(TerritoryWars.class);
    private final SwingWatch swings = mock(SwingWatch.class);
    private final MockedStatic<Radar> radar = mockStatic(Radar.class);

    private final List<String> told = new ArrayList<>();
    private final Set<Class<?>> started = new HashSet<>();
    private final Set<Class<?>> completed = new HashSet<>();

    /** The page that is open now, {@code null} for none. */
    private String window;

    private String page;
    private Runnable watch;
    private ScriptPlay play;
    private PlayerPlay players;
    private Player player;

    @BeforeEach
    void setUp() {
        final Q00255_Tutorial script =
                new Q00255_Tutorial(bag, quests, movements, drops, ScriptPlay.timers(), swings, wars);
        play = new ScriptPlay(script);
        players = new PlayerPlay(play, script);
        player = play.player();
        when(player.getMaxHp()).thenReturn(MAX_HP);
        when(player.getCurrentHp()).thenReturn((double) MAX_HP);
        listen();
        when(quests.of(same(player), any())).thenAnswer(call -> progressOf(call.getArgument(1)));
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
    }

    private void listen() {
        final ClientPort port = player.getPort();
        doAnswer(call -> tell(call.getArgument(0))).when(player).tell(any(ViewEvent.class));
        doAnswer(call -> tell(call.getArgument(0))).when(port).emit(any());
        doAnswer(call -> {
                    page = nameOf(call.<HtmlDialog>getArgument(0).getHtml());
                    return told.add("page " + page);
                })
                .when(player)
                .showHtml(any());
        radar.when(() -> Radar.mark(same(player), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> told.add(
                        "arrow %d %d %d".formatted(call.getArgument(1), call.getArgument(2), call.getArgument(3))));
        radar.when(() -> Radar.unmark(same(player), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> told.add(
                        "no arrow %d %d %d".formatted(call.getArgument(1), call.getArgument(2), call.getArgument(3))));
        doAnswer(call -> told.add("exp %d sp %d".formatted(call.getArgument(1), call.getArgument(2))))
                .when(quests)
                .rewardExperience(same(player), anyLong(), anyInt());
        doAnswer(_ -> told.add("milestone")).when(quests).playMilestone(player);
        doAnswer(call -> told.add("drop %d %d".formatted(call.getArgument(2), call.getArgument(3))))
                .when(drops)
                .drop(any(), same(player), anyInt(), anyLong());
        doAnswer(call -> {
                    final Location place = call.getArgument(1);
                    return told.add("teleport %d %d %d".formatted(place.getX(), place.getY(), place.getZ()));
                })
                .when(movements)
                .teleportNear(same(player), any());
        doAnswer(call -> watch = call.getArgument(2)).when(swings).begin(any(), same(player), any());
        doAnswer(_ -> watch = null).when(swings).end(any(), same(player));
    }

    @AfterEach
    void tearDown() {
        play.close();
        radar.close();
    }

    private Object tell(ViewEvent event) {
        switch (event) {
            case VoicePlayed voice -> told.add(voice.file().replace("tutorial_voice_", "voice "));
            case SoundPlayed(String file) -> told.add(file.equals("ItemSound.quest_tutorial") ? "sound" : file);
            case TutorialMarkShown(int number) -> told.add("mark " + number);
            case QuestMarked(int quest, int step) -> told.add("journal %d %d".formatted(quest, step));
            case TutorialEventsAwaited(int events) -> told.add(awaits(events));
            case TutorialClosed _ -> {
                window = null;
                told.add("closed");
            }
            case HtmlDialogShown shown -> {
                assertThat(shown.scope()).isEqualTo(HtmlActionScope.TUTORIAL_HTML);
                window = nameOf(shown.html());
                told.add("window " + window);
            }
            default -> {
                // That the click is answered belongs to the script API.
            }
        }
        return null;
    }

    private static String awaits(int events) {
        if (Integer.bitCount(events) == 1) {
            return "awaits " + events;
        }
        final StringBuilder text = new StringBuilder("awaits");
        for (int bit = 1; bit > 0; bit <<= 1) {
            if (((events ^ EVERYTHING) & bit) != 0) {
                text.append((events & bit) != 0 ? " +" : " -").append(bit);
            }
        }
        return text.toString();
    }

    private static String nameOf(String html) {
        final String name = html.replaceAll("<[^>]*>", "").replaceAll(".*/", "");
        assertThat(FOLDER.resolve(name)).exists();
        return name.replace(".html", "");
    }

    private QuestProgress progressOf(Class<?> quest) {
        final QuestProgress progress = mock(QuestProgress.class);
        when(progress.isStarted()).thenReturn(started.contains(quest));
        when(progress.isCompleted()).thenReturn(completed.contains(quest));
        return progress;
    }

    /** All since the last question, in any order: the client gets it at once. */
    private void assertTold(String expected) {
        final List<String> since = List.copyOf(told);
        told.clear();
        assertThat(since)
                .containsExactlyInAnyOrder(
                        (expected == null) || expected.isEmpty() ? new String[0] : expected.split("; "));
    }

    private void is(PlayerClass of, int level) {
        when(player.getPlayerClass()).thenReturn(of);
        when(player.getRace()).thenReturn(of.getRace());
        when(player.isMageClass()).thenReturn(of.isMage());
        when(player.getLevel()).thenReturn(level);
    }

    private void grow(int level) {
        when(player.getLevel()).thenReturn(level);
        players.changeLevel(player);
    }

    private void enter() {
        players.enter(player);
    }

    /** With the first page before them. */
    private void begin(PlayerClass of) {
        is(of, 1);
        enter();
        play.pass(FIRST_PAGE);
        told.clear();
    }

    private void leave() {
        WorldLoopExtension.runInPass(() -> Lives.end(player));
        watch = null;
        window = null;
    }

    private void comeBack() {
        leave();
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
        enter();
    }

    /** The server tells of a click only when the open page offers the link. */
    private void follow(String link) {
        assertThat(window).as("the open page").isNotNull();
        assertThat(linksOf(window)).contains(link);
        play.happens(new TutorialLinkFollowed(player, link));
    }

    /** As a link of the page {@code from}. */
    private void follow(String from, String link) {
        window = from;
        follow(link);
    }

    private void choose(Npc npc, String event) {
        assertThat(linksOf(page)).contains("Script Q00255_Tutorial " + event);
        play.click(player, npc, event);
    }

    private static List<String> linksOf(String page) {
        try {
            return LINK.matcher(Files.readString(FOLDER.resolve(page + ".html")))
                    .results()
                    .map(link -> link.group(1))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void report(int event) {
        play.happens(new TutorialEventReported(player, event));
    }

    private void press(int mark) {
        players.pressMark(player, mark);
    }

    private void slayAGremlin() {
        play.kill(player, GREMLIN);
    }

    private void pickUp(int itemId) {
        bag.with(itemId, 1);
        play.happens(new ItemPickedUp(player, itemId));
    }

    /** The bag would count a stack of none as held. */
    private void hold(int itemId, long count) {
        if (count > 0) {
            bag.with(itemId, count);
        }
    }

    private void sitDown() {
        play.happens(new PlayerSatDown(player));
    }

    private void swingAtThePlayer(int hp) {
        when(player.getCurrentHp()).thenReturn((double) hp);
        if (watch != null) {
            WorldLoopExtension.runInPass(watch);
        }
    }

    @Nested
    class Lessons {
        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({
            "FIGHTER, human-fighter, 001a",
            "MAGE, human-mage, 001b",
            "ELVEN_FIGHTER, elven-fighter, 001c",
            "ELVEN_MAGE, elven-mage, 001d",
            "DARK_FIGHTER, delf-fighter, 001e",
            "DARK_MAGE, delf-mage, 001f",
            "ORC_FIGHTER, orc-fighter, 001g",
            "ORC_MAGE, orc-mage, 001h",
            "DWARVEN_FIGHTER, dwarven-fighter, 001i",
            "MALE_SOLDIER, kamael, 001k",
            "FEMALE_SOLDIER, kamael, 001k"
        })
        void firstEntry_shouldOpenTheFirstPageOfTheClass_after5Seconds(PlayerClass of, String first, String voice) {
            is(of, 1);
            enter();
            assertTold("awaits");

            play.pass(Duration.ofMillis(4_999));
            assertTold("");
            play.pass(Duration.ofMillis(1));
            assertTold("voice " + voice + "; window tutorial-" + first + "-001");
            assertThat(bag.content()).isEqualTo(Map.of(GUIDE_BOOK, 1L));

            play.pass(HALF_A_MINUTE);
            assertTold("voice 002");
            play.pass(A_MINUTE);
            assertTold("");
        }

        @Test
        void firstEntry_shouldBringTheGuideAlone_toAClassNobodyBeginsWith() {
            is(PlayerClass.WARRIOR, 5);
            enter();
            assertTold("awaits");

            play.pass(FIRST_PAGE);

            assertTold("");
            assertThat(bag.content()).isEqualTo(Map.of(GUIDE_BOOK, 1L));
            play.pass(HALF_A_MINUTE);
            assertTold("voice 002");
        }

        @Test
        void firstPage_shouldBringNoSecondGuide() {
            bag.with(GUIDE_BOOK, 1);

            begin(PlayerClass.FIGHTER);

            assertThat(bag.count(player, GUIDE_BOOK)).isEqualTo(1);
        }

        @Test
        void lessons_shouldGoOn_byLinksAndReports() {
            begin(PlayerClass.FIGHTER);

            follow("link tutorial_close_2");
            assertTold("voice 003; window tutorial-02; awaits +1");
            report(1);
            assertTold("voice 004; window tutorial-03; sound; awaits +2");
            report(2);
            assertTold("voice 005; window tutorial-05; sound; awaits +8");
            report(8);
            assertTold("window tutorial-human-fighter-007; sound; arrow -71424 258336 -3109; voice 007");
            follow("link tutorial_close_12");
            assertTold("closed");

            // The voice that waits behind the first page is for who stays before it.
            play.pass(HALF_A_MINUTE);
            assertTold("");
            comeBack();
            assertTold("mark 2; sound; awaits");
        }

        @Test
        void lessons_shouldAskBeforeTheyEnd_andGoBack() {
            begin(PlayerClass.MAGE);
            follow("link tutorial_close_2");
            told.clear();

            follow("link tutorial_close_7");
            assertTold("window tutorial-100; awaits");
            follow("link tutorial_close_2");
            assertTold("voice 003; window tutorial-02; awaits +1");

            report(1);
            told.clear();
            follow("link tutorial_close_8");
            assertTold("window tutorial-101; awaits");
            follow("link tutorial_close_3");
            assertTold("window tutorial-03; awaits +2");

            report(2);
            told.clear();
            follow("link tutorial_close_10");
            assertTold("window tutorial-103; awaits");
            follow("link tutorial_close_5");
            assertTold("window tutorial-05; awaits +8");
        }

        @Test
        void lessonsLeft_shouldShowTheMark_andSpeakOnceMore() {
            begin(PlayerClass.FIGHTER);
            play.pass(HALF_A_MINUTE);
            follow("link tutorial_close_2");
            follow("link tutorial_close_7");
            told.clear();

            follow("link tutorial_close_1");
            assertTold("closed; voice 006; mark 1; sound");

            play.pass(Duration.ofSeconds(29));
            assertTold("");
            play.pass(Duration.ofSeconds(1));
            assertTold("voice 008");
            play.pass(A_MINUTE);
            assertTold("");
        }

        @Test
        void lessonsLeftEarly_shouldNotBeginASecondTimer() {
            begin(PlayerClass.FIGHTER);
            play.pass(Duration.ofSeconds(10));
            leaveTheLessons();

            play.pass(Duration.ofSeconds(20));
            assertTold("voice 008");

            // A second timer of the first time would speak within these 29 seconds.
            leaveTheLessons();
            play.pass(Duration.ofSeconds(10));
            play.pass(Duration.ofSeconds(19));
            assertTold("");
            play.pass(Duration.ofSeconds(1));
            assertTold("voice 008");
        }

        private void leaveTheLessons() {
            follow("tutorial-100", "link tutorial_close_1");
            told.clear();
        }

        @Test
        void firstPage_shouldNotCome_toWhoIsDead() {
            is(PlayerClass.FIGHTER, 1);
            enter();
            told.clear();
            when(player.isDead()).thenReturn(true);

            play.pass(FIRST_PAGE);

            assertTold("");
            assertThat(bag.content()).isEmpty();
            when(player.isDead()).thenReturn(false);
            comeBack();
            assertTold("voice 006; mark 1; sound; awaits");
        }

        @Test
        void firstPage_shouldNotCome_toWhoHasLeft() {
            is(PlayerClass.FIGHTER, 1);
            enter();
            told.clear();
            leave();

            play.pass(A_MINUTE);

            assertTold("");
            assertThat(bag.content()).isEmpty();
        }

        @Test
        void link_shouldDoNothing_whenItIsOfAnotherScript() {
            begin(PlayerClass.FIGHTER);

            play.happens(new TutorialLinkFollowed(player, "Script ClassMaster 1"));

            assertTold("");
        }

        @Test
        void entry_shouldGoOnWhereTheNewcomerWas() {
            begin(PlayerClass.FIGHTER);
            comeBack();
            assertTold("voice 006; mark 1; sound; awaits");

            press(1);
            told.clear();
            comeBack();
            assertTold("mark 2; sound; awaits");

            final Npc helper = play.npc(Village.HUMAN_FIGHTERS.helper());
            play.firstTalk(player, helper);
            play.pass(HALF_A_MINUTE);
            bag.with(GEMSTONE, 1);
            play.firstTalk(player, helper);
            told.clear();
            comeBack();
            assertTold("mark 12; sound; awaits");

            press(7);
            told.clear();
            comeBack();
            assertTold("awaits");
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "FIGHTER, -71424 258336 -3109, human-fighter-008, 21, a",
            "MAGE, -91036 248044 -3568, human-mage-008, 21a, b",
            "ELVEN_FIGHTER, 46112 41200 -3504, elf-008, 21b, c",
            "ELVEN_MAGE, 46112 41200 -3504, elf-008, 21c, c",
            "DARK_FIGHTER, 28384 11056 -4233, delf-008, 21g, e",
            "DARK_MAGE, 28384 11056 -4233, delf-008, 21h, d",
            "ORC_FIGHTER, -56736 -113680 -672, orc-008, 21d, f",
            "ORC_MAGE, -56736 -113680 -672, orc-008, 21e, f",
            "DWARVEN_FIGHTER, 108567 -173994 -406, dwarven-fighter-008, 21f, g",
            "MALE_SOLDIER, -125872 38016 1251, kamael-008, 21i, i",
            "FEMALE_SOLDIER, -125872 38016 1251, kamael-008, 21j, i"
        })
        void marksByClass_shouldOpenTheirPage(
                PlayerClass of, String helper, String masters, String transfer, String weapon) {
            begin(of);

            press(1);
            assertTold("voice 007; window tutorial-human-fighter-007; arrow " + helper);
            press(2);
            assertTold("window tutorial-" + masters);
            press(5);
            assertTold("window tutorial-11; arrow " + helper);
            press(13);
            assertTold("window tutorial-" + transfer);
            press(25);
            assertTold("window tutorial-newbie-002" + weapon);
            report(8);
            assertTold("window tutorial-human-fighter-007; sound; voice 007; arrow " + helper);
        }

        @Test
        void marksByClass_shouldOpenNoneOfThem_onceTheClassHasChanged() {
            is(PlayerClass.WARRIOR, 20);

            press(1);
            assertTold("voice 007");
            press(2);
            press(13);
            press(25);
            assertTold("");
            press(5);
            assertTold("window tutorial-11");
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({
            "7, 15", "8, 18", "10, 19", "12, 15", "16, 30", "17, 27", "23, 24", "29, 32", "30, 33", "31, 34", "32, 35"
        })
        void mark_shouldOpenItsPage(int mark, String expected) {
            is(PlayerClass.GLADIATOR, 76);

            press(mark);

            assertTold("window tutorial-" + expected);
        }

        @ParameterizedTest
        @ValueSource(ints = {0, 4, 6, 14, 18, 19, 20, 22, 26, 28, 35, 717, 1001})
        void mark_shouldDoNothing_whenItIsNoneOfTheTutorial(int mark) {
            begin(PlayerClass.FIGHTER);

            press(mark);

            assertTold("");
        }

        /** The step is seen at the Gremlin. */
        @ParameterizedTest
        @ValueSource(strings = {"mark 1", "report 8", "link tutorial_close_1", "link tutorial_close_2"})
        void lessons_shouldNotTakeTheNewcomerBack_rightAfterTheFirstTalk(String lesson) {
            begin(PlayerClass.FIGHTER);
            play.firstTalk(player, play.npc(Village.HUMAN_FIGHTERS.helper()));

            switch (lesson) {
                case "mark 1" -> press(1);
                case "report 8" -> report(8);
                default -> follow("tutorial-100", lesson);
            }
            told.clear();

            slayAGremlin();
            assertTold("tutorial_voice_011; mark 3; drop 6353 1; sound");
        }

        /** The step is seen at the helper. */
        @Test
        void marksAndLinks_shouldNotTakeTheNewcomerBack() {
            begin(PlayerClass.FIGHTER);
            final Npc helper = play.npc(Village.HUMAN_FIGHTERS.helper());
            play.firstTalk(player, helper);
            play.pass(HALF_A_MINUTE);

            press(1);
            report(8);
            follow("tutorial-100", "link tutorial_close_2");
            follow("tutorial-100", "link tutorial_close_1");
            told.clear();

            play.firstTalk(player, helper);
            assertTold("page 30009-002");
            play.pass(HALF_A_MINUTE);
            assertTold("");
        }
    }

    @Nested
    class Villages {
        private static final String PEOPLE = """
                30009, FIGHTER,         30008, 1067, -71424 258336 -3109,   30009-001, 30009-002, 30009-003,  30009-004, 30009-005, a, a
                30019, MAGE,            30017, 1068, -91036 248044 -3568,   30019-001, 30019-002, 30019-003,  30019-004, 30009-005, b, b
                30400, ELVEN_FIGHTER,   30370, 1069, 46112 41200 -3504,     30009-001, 30009-002, 30400-003f, 30400-004, 30009-005, a, c
                30400, ELVEN_MAGE,      30370, 1069, 46112 41200 -3504,     30019-001, 30019-002, 30400-003m, 30400-004, 30009-005, b, c
                30131, DARK_FIGHTER,    30129, 1070, 28384 11056 -4233,     30009-001, 30009-002, 30131-003f, 30131-004, 30009-005, a, d
                30131, DARK_MAGE,       30129, 1070, 28384 11056 -4233,     30019-001, 30019-002, 30131-003m, 30131-004, 30009-005, b, d
                30575, ORC_FIGHTER,     30573, 1496, -56736 -113680 -672,   30009-001, 30009-002, 30575-003f, 30575-004, 30009-005, a, e
                30575, ORC_MAGE,        30573, 1496, -56736 -113680 -672,   30575-001, 30575-002, 30575-003m, 30575-004, 30009-005, c, e
                30530, DWARVEN_FIGHTER, 30528, 1498, 108567 -173994 -406,   30009-001, 30009-002, 30530-003,  30530-004, 30009-005, a, f
                32134, MALE_SOLDIER,    32133, 9881, -125872 38016 1251,    32134-001, 32134-002, 32134-003,  32134-004, 32134-005, a, g
                32134, FEMALE_SOLDIER,  32133, 9881, -125872 38016 1251,    32134-001, 32134-002, 32134-003,  32134-004, 32134-005, a, g
                """;

        /** The whole way, from the first word of the helper to the gift of the master. */
        @ParameterizedTest(name = "{1} at {0}")
        @CsvSource(textBlock = PEOPLE)
        void newcomer_shouldComeFromTheHelperToTheMaster(
                int helperId,
                PlayerClass of,
                int masterId,
                int recommendation,
                String place,
                String first,
                String again,
                String forTheGemstone,
                String notHandedOver,
                String afterwards,
                String voice,
                String voiceOfTheMaster) {
            begin(of);
            bag.takeAll(player, GUIDE_BOOK);
            final Npc helper = play.npc(helperId);
            final Npc master = play.npc(masterId);
            final boolean spiritshots = Set.of(PlayerClass.MAGE, PlayerClass.ELVEN_MAGE, PlayerClass.DARK_MAGE)
                    .contains(of);
            final int shot = spiritshots ? SPIRITSHOT : SOULSHOT;
            final String voiceOfTheShots = spiritshots ? "; voice 027" : "; voice 026";

            play.firstTalk(player, master);
            assertTold("page " + masterId + "-003");
            play.firstTalk(player, helper);
            assertTold("page " + first + "; no arrow " + place + "; awaits +1048576");
            play.firstTalk(player, helper);
            assertTold("page " + first + "; no arrow " + place + "; awaits +1048576");
            play.pass(HALF_A_MINUTE);
            assertTold("voice 009" + voice);
            play.firstTalk(player, helper);
            assertTold("page " + again);

            slayAGremlin();
            assertTold("tutorial_voice_011; mark 3; drop 6353 1; sound");
            play.firstTalk(player, helper);
            assertTold("page " + again);
            bag.with(GEMSTONE, 2);
            play.firstTalk(player, helper);
            assertTold("page " + forTheGemstone + voiceOfTheShots);
            assertThat(bag.content()).isEqualTo(Map.of(recommendation, 1L, shot, spiritshots ? 100L : 200L));
            play.pass(HALF_A_MINUTE);
            assertTold("voice 010" + voiceOfTheMaster);
            play.firstTalk(player, helper);
            assertTold("page " + notHandedOver);

            play.firstTalk(player, master);
            assertTold("page " + masterId + "-001");
            choose(master, "31");
            assertTold("page " + masterId + "-002; exp 0 sp 50" + voiceOfTheShots
                    + (masterId == 32133 ? "; arrow -119692 44504 380" : ""));
            assertThat(bag.content())
                    .isEqualTo(Map.of(shot, spiritshots && (masterId == 30008) ? 200L : spiritshots ? 300L : 400L));
            play.pass(A_MINUTE);
            assertTold("voice 025; mark 7; sound");

            play.firstTalk(player, helper);
            assertTold("page " + afterwards);
            play.firstTalk(player, master);
            assertTold("page " + masterId + "-004");
        }

        @ParameterizedTest(name = "{1} at {0}")
        @CsvSource({
            "30009, MAGE",
            "30009, WARRIOR",
            "30009, ELVEN_FIGHTER",
            "30019, FIGHTER",
            "30019, WIZARD",
            "30019, ELVEN_MAGE",
            "30400, DARK_FIGHTER",
            "30131, ELVEN_MAGE",
            "30575, DWARVEN_FIGHTER",
            "30530, ORC_FIGHTER",
            "32134, FIGHTER"
        })
        void helper_shouldSendAwayWhoIsNoneOfTheirs(int helper, PlayerClass of) {
            begin(of);

            play.firstTalk(player, play.npc(helper));

            assertTold("page 30009-006");
            play.pass(Duration.ofSeconds(29));
            assertTold("");
        }

        /** Somebody who had no first page, as they came at a higher level, is at the same step. */
        @ParameterizedTest(name = "{1} at {0}")
        @CsvSource({"30400, ELVEN_KNIGHT, 30009-001", "30131, DARK_WIZARD, 30019-001", "32134, WARDER, 32134-001"})
        void helper_shouldSendTheirPeopleToTheGremlins_afterAClassTransferToo(
                int helper, PlayerClass of, String first) {
            is(of, 20);
            enter();

            play.firstTalk(player, play.npc(helper));

            final Location place = Village.ALL.stream()
                    .filter(village -> village.helper() == helper)
                    .findFirst()
                    .orElseThrow()
                    .place();
            assertTold("page %s; no arrow %d %d %d; awaits 1048576"
                    .formatted(first, place.getX(), place.getY(), place.getZ()));
        }

        @ParameterizedTest(name = "{1} at {0}: {2}, {4}")
        @CsvSource({
            "30009, MAGE, 30009-002, 30009-003, 1067, 5790, 100",
            "30009, ORC_MAGE, 30009-002, 30009-003, 1067, 5789, 200",
            "30019, FIGHTER, 30019-002, 30019-003, 1068, 5789, 200",
            "30400, ORC_MAGE, 30019-002, 30400-003m, 1069, 5789, 200",
            "30131, ORC_MAGE, 30019-002, 30131-003m, 1070, 5789, 200",
            "30131, FIGHTER, 30009-002, 30131-003f, 1070, 5789, 200",
            "30575, MAGE, 30575-002, 30575-003m, 1496, 5789, 200",
            "30530, MAGE, 30009-002, 30530-003, 1498, 5790, 100",
            "32134, MAGE, 32134-002, 32134-003, 9881, 5789, 200",
            "32134, TROOPER, 32134-002, 32134-003, 9881, 5789, 200"
        })
        void helper_shouldServeEverybody_fromTheFirstGremlinOn(
                int helperId,
                PlayerClass of,
                String again,
                String forTheGemstone,
                int recommendation,
                int shot,
                long count) {
            hasBeenSent(of);
            final Npc helper = play.npc(helperId);

            play.firstTalk(player, helper);
            assertTold("page " + again);
            bag.with(GEMSTONE, 1);
            play.firstTalk(player, helper);

            assertTold("page " + forTheGemstone + (shot == SPIRITSHOT ? "; voice 027" : "; voice 026"));
            assertThat(bag.content()).isEqualTo(Map.of(recommendation, 1L, shot, count));
        }

        /** Every kind has its own helper first; the class only changes here so that the other helpers can be asked about it. */
        private void hasBeenSent(PlayerClass of) {
            begin(of);
            final Village own = Beginner.of(player).map(Beginner::village).orElse(Village.KAMAEL);
            play.firstTalk(player, play.npc(own.helper()));
            play.pass(HALF_A_MINUTE);
            bag.takeAll(player, GUIDE_BOOK);
            told.clear();
        }

        @ParameterizedTest(name = "{1} with {2} Soulshots and {3} Spiritshots at {0}: {4}")
        @CsvSource({
            "30009, FIGHTER, 1, 0, ''",
            "30009, FIGHTER, 0, 1, 026",
            "30019, MAGE, 1, 0, ''",
            "30019, MAGE, 0, 1, ''",
            "30575, ORC_MAGE, 1, 0, ''",
            "30575, ORC_MAGE, 0, 1, 026",
            "32134, MALE_SOLDIER, 1, 0, ''"
        })
        void helper_shouldGiveShotsToWhoHasNone(
                int helper, PlayerClass of, long soulshots, long spiritshots, String voice) {
            hasBeenSent(of);
            hold(SOULSHOT, soulshots);
            hold(SPIRITSHOT, spiritshots);
            hold(GEMSTONE, 1);

            play.firstTalk(player, play.npc(helper));

            assertThat(told).hasSize(voice.isEmpty() ? 1 : 2);
            assertThat(bag.count(player, SOULSHOT)).isEqualTo(voice.isEmpty() ? soulshots : 200);
            assertThat(bag.count(player, SPIRITSHOT)).isEqualTo(spiritshots);
        }

        @Test
        void gremlin_shouldDropTheGemstone_whileThePlayerHasNone() {
            begin(PlayerClass.FIGHTER);
            slayAGremlin();
            assertTold("");

            play.firstTalk(player, play.npc(30009));
            told.clear();
            slayAGremlin();
            assertTold("tutorial_voice_011; mark 3; drop 6353 1; sound");
            slayAGremlin();
            assertTold("drop 6353 1; sound");
            bag.with(GEMSTONE, 1);
            slayAGremlin();
            assertTold("");

            // The word of the helper is for who has not slain one yet.
            play.pass(HALF_A_MINUTE);
            assertTold("");

            play.firstTalk(player, play.npc(30009));
            told.clear();
            slayAGremlin();
            assertTold("");
        }

        @Test
        void helper_shouldNameTheMasterOnce_whenTheGemstoneComesEarly() {
            begin(PlayerClass.FIGHTER);
            final Npc helper = play.npc(30009);
            play.firstTalk(player, helper);
            play.pass(Duration.ofSeconds(20));
            slayAGremlin();
            bag.with(GEMSTONE, 1);
            play.firstTalk(player, helper);
            told.clear();

            play.pass(Duration.ofSeconds(10));
            assertTold("voice 010a");
            play.pass(HALF_A_MINUTE);
            assertTold("");
        }

        @Test
        void helperAndMaster_shouldNotSpeakToTheDead() {
            begin(PlayerClass.FIGHTER);
            final Npc helper = play.npc(30009);
            final Npc master = play.npc(30008);
            play.firstTalk(player, helper);
            when(player.isDead()).thenReturn(true);
            told.clear();

            play.pass(HALF_A_MINUTE);
            assertTold("");

            when(player.isDead()).thenReturn(false);
            bag.with(1067, 1);
            play.firstTalk(player, master);
            choose(master, "31");
            told.clear();
            when(player.isDead()).thenReturn(true);
            play.pass(A_MINUTE);
            assertTold("");
        }

        @ParameterizedTest(
                name = "{0} pays a {2} with {3} Soulshots and {4} Spiritshots, been to the guide {5}: {7} of {6}")
        @CsvSource({
            "30008, 1067, FIGHTER, 201, 101, false, 5789, 200",
            "30008, 1067, FIGHTER, 0, 0, true, , 0",
            "30008, 1067, MAGE, 201, 101, false, 5790, 100",
            "30008, 1067, ORC_MAGE, 0, 0, false, 5789, 200",
            "30017, 1068, FIGHTER, 200, 101, false, 5789, 200",
            "30017, 1068, FIGHTER, 200, 101, true, 5789, 200",
            "30017, 1068, FIGHTER, 201, 0, false, , 0",
            "30017, 1068, MAGE, 200, 100, true, 5790, 200",
            "30017, 1068, MAGE, 201, 0, false, , 0",
            "30017, 1068, MAGE, 0, 101, false, , 0",
            "30017, 1068, ORC_MAGE, 200, 101, false, 5789, 200",
            "30370, 1069, ELVEN_MAGE, 200, 100, false, 5790, 200",
            "30370, 1069, ORC_MAGE, 0, 0, false, 5789, 200",
            "30129, 1070, DARK_MAGE, 200, 100, false, 5790, 200",
            "30129, 1070, DARK_FIGHTER, 201, 0, false, , 0",
            "30573, 1496, ORC_MAGE, 200, 101, false, 5789, 200",
            "30573, 1496, MAGE, 200, 101, false, 5789, 200",
            "30573, 1496, ORC_FIGHTER, 201, 0, false, , 0",
            "30528, 1498, DWARVEN_FIGHTER, 200, 0, false, 5789, 200",
            "30528, 1498, MAGE, 0, 100, false, 5790, 100",
            "32133, 9881, MALE_SOLDIER, 201, 0, false, 5789, 200",
            "32133, 9881, MAGE, 0, 0, false, 5789, 200",
            "32133, 9881, MALE_SOLDIER, 0, 0, true, , 0"
        })
        void master_shouldPay_byTheirRule(
                int masterId,
                int recommendation,
                PlayerClass of,
                long soulshots,
                long spiritshots,
                boolean hasBeenToTheGuide,
                Integer shot,
                long count) {
            begin(of);
            bag.takeAll(player, GUIDE_BOOK);
            if (hasBeenToTheGuide) {
                WorldLoopExtension.runInPass(() -> Q00255_Tutorial.leaveToTheGuide(player));
            }
            hold(recommendation, 1);
            hold(SOULSHOT, soulshots);
            hold(SPIRITSHOT, spiritshots);
            final Npc master = play.npc(masterId);
            play.firstTalk(player, master);
            told.clear();

            choose(master, "31");

            final String arrow = masterId == 32133 ? "; arrow -119692 44504 380" : "";
            final String payment = shot == null ? "" : "; exp 0 sp 50; voice " + (shot == SPIRITSHOT ? "027" : "026");
            assertTold("page " + masterId + "-002" + payment + arrow);
            assertThat(bag.has(player, recommendation)).isFalse();
            assertThat(bag.count(player, SOULSHOT))
                    .isEqualTo(soulshots + (Integer.valueOf(SOULSHOT).equals(shot) ? count : 0));
            assertThat(bag.count(player, SPIRITSHOT))
                    .isEqualTo(spiritshots + (Integer.valueOf(SPIRITSHOT).equals(shot) ? count : 0));
        }

        @ParameterizedTest(name = "{0}: {2}")
        @CsvSource({"30008, 1067, 1", "30017, 1068, 1", "32133, 9881, 0"})
        void master_shouldTakeOneRecommendation_andTheOneOfTheKamaelAll(int masterId, int recommendation, long left) {
            begin(PlayerClass.FIGHTER);
            bag.with(recommendation, 2);
            final Npc master = play.npc(masterId);
            play.firstTalk(player, master);

            choose(master, "31");

            assertThat(bag.count(player, recommendation)).isEqualTo(left);
        }

        /** The page is still open when the recommendation is gone. */
        @Test
        void master_shouldPayOnce_whenTheLinkIsFollowedTwice() {
            begin(PlayerClass.FIGHTER);
            bag.with(1067, 1);
            final Npc master = play.npc(30008);
            play.firstTalk(player, master);
            play.click(player, master, "31");
            told.clear();

            play.click(player, master, "31");

            assertTold("");
            assertThat(bag.count(player, SOULSHOT)).isEqualTo(200);
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "30008, -84081 243277 -3723",
            "30017, -84081 243277 -3723",
            "30370, 45475 48359 -3060",
            "30129, 17024 13296 -3744",
            "30573, -45032 -113598 -192",
            "30528, 115632 -177996 -905"
        })
        void master_shouldShowTheWayTheNewcomerChooses(int masterId, String village) {
            begin(PlayerClass.FIGHTER);
            final Npc master = play.npc(masterId);
            page = masterId + "-002";

            choose(master, "42");
            assertTold("page " + masterId + "-006; arrow " + village);
            page = masterId + "-002";
            choose(master, "41");
            assertTold("page " + masterId + "-005; teleport -120050 44500 360; arrow -119692 44504 380");
        }

        @Test
        void guide_shouldTakeTheNewcomerOver() {
            begin(PlayerClass.FIGHTER);

            WorldLoopExtension.runInPass(() -> Q00255_Tutorial.leaveToTheGuide(player));

            play.firstTalk(player, play.npc(30009));
            assertTold("page 30009-005");
            play.firstTalk(player, play.npc(30008));
            assertTold("page 30008-004");
            slayAGremlin();
            assertTold("");
        }
    }

    @Nested
    class Newcomers {
        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "1, voice 004; window tutorial-03; sound; awaits +2",
            "2, voice 005; window tutorial-05; sound; awaits +8",
            "8, window tutorial-human-fighter-007; sound; arrow -71424 258336 -3109; voice 007",
            "256, voice 017; mark 10; sound; awaits -256 +8388608",
            "1048576, mark 5; voice 013; sound",
            "2097152, mark 23; voice 012; sound",
            "8388608, voice 018; window tutorial-21z; awaits"
        })
        void report_shouldBeAnswered_belowLevel6(int event, String expected) {
            begin(PlayerClass.FIGHTER);
            is(PlayerClass.FIGHTER, 6);
            report(event);
            assertTold("");

            is(PlayerClass.FIGHTER, 5);
            report(event);

            assertTold(expected);
        }

        @ParameterizedTest
        @ValueSource(ints = {5, 6, 80})
        void death_shouldBeAnswered_atAnyLevel(int level) {
            begin(PlayerClass.FIGHTER);
            is(PlayerClass.FIGHTER, level);

            report(512);

            assertTold("mark 8; voice 016; sound");
            is(PlayerClass.FIGHTER, 5);
            comeBack();
            assertTold("voice 006; mark 1; sound; awaits -512");
        }

        @ParameterizedTest
        @ValueSource(ints = {0, -2, -7, 3, 4, 16, 8_192, 524_288, Integer.MIN_VALUE})
        void report_shouldBeLeftAlone_whenItNamesNoEvent(int event) {
            begin(PlayerClass.FIGHTER);

            report(event);

            assertTold("");
        }

        @Test
        void wound_shouldBringTheAdviceToRest_once() {
            begin(PlayerClass.FIGHTER);

            swingAtThePlayer(61);
            assertTold("");
            sitDown();
            assertTold("");
            swingAtThePlayer(60);
            assertTold("voice 017; mark 10; sound; awaits -256 +8388608");
            assertThat(watch).isNull();

            sitDown();
            assertTold("voice 018; window tutorial-21z; awaits -256");
            sitDown();
            assertTold("");
            comeBack();
            assertTold("voice 006; mark 1; sound; awaits -256");
            assertThat(watch).isNull();
        }

        @Test
        void adviceToRest_shouldEnd_whenTheClientIsAskedForAnythingElse() {
            begin(PlayerClass.FIGHTER);
            swingAtThePlayer(10);
            press(3);
            assertTold("voice 017; mark 10; sound; awaits -256 +8388608; window tutorial-09; awaits -256 +1048576");

            sitDown();

            assertTold("");
        }

        @Test
        void wound_shouldBeWatchedFor_onlyBelowLevel6() {
            is(PlayerClass.FIGHTER, 5);
            enter();
            assertThat(watch).isNotNull();
            told.clear();

            is(PlayerClass.FIGHTER, 6);
            swingAtThePlayer(10);
            assertTold("");
            grow(6);
            assertThat(watch).isNull();

            comeBack();
            assertThat(watch).isNull();
        }

        @Test
        void rest_shouldNotBeAnswered_atLevel6() {
            begin(PlayerClass.FIGHTER);
            swingAtThePlayer(10);
            is(PlayerClass.FIGHTER, 6);
            told.clear();

            sitDown();

            assertTold("");
        }

        @Test
        void gemstone_shouldBeAnswered_onceTheMarkWasPressed() {
            begin(PlayerClass.FIGHTER);
            pickUp(GEMSTONE);
            assertTold("");

            press(3);
            assertTold("window tutorial-09; awaits +1048576");
            pickUp(GUIDE_BOOK);
            assertTold("");
            pickUp(GEMSTONE);
            assertTold("mark 5; voice 013; sound");
            pickUp(GEMSTONE);
            assertTold("");

            press(3);
            is(PlayerClass.FIGHTER, 6);
            told.clear();
            pickUp(GEMSTONE);
            assertTold("");
        }

        @Test
        void adena_shouldBeAnsweredOnce() {
            begin(PlayerClass.FIGHTER);
            is(PlayerClass.FIGHTER, 6);
            pickUp(ADENA);
            assertTold("");

            is(PlayerClass.FIGHTER, 5);
            pickUp(ADENA);
            assertTold("mark 23; voice 012; sound");
            pickUp(ADENA);
            assertTold("");
            comeBack();
            assertTold("voice 006; mark 1; sound; awaits -2097152");
        }

        /** From the first entry to level 6, with one exit in between: nothing is told twice. */
        @Test
        void newcomer_shouldReachLevel6() {
            begin(PlayerClass.ELVEN_MAGE);
            pickUp(ADENA);
            swingAtThePlayer(20);
            sitDown();
            comeBack();
            told.clear();

            pickUp(ADENA);
            swingAtThePlayer(20);
            sitDown();
            assertTold("");
            grow(2);
            grow(3);
            grow(4);
            assertTold("");
            grow(5);
            assertTold("awaits -256 -2097152");
            grow(6);
            assertTold("voice 020; mark 24; sound; awaits -256 -2097152 -134217728");
        }
    }

    @Nested
    class Levels {
        private static final String HINTS = """
                FIGHTER,         5,  arrow -83020 242553 -3718; voice 014; mark 9; sound; awaits -1024
                ELVEN_FIGHTER,   5,  arrow 45061 52468 -2796; voice 014; mark 9; sound; awaits -1024
                DARK_FIGHTER,    5,  arrow 10447 14620 -4242; voice 014; mark 9; sound; awaits -1024
                ORC_FIGHTER,     5,  arrow -46389 -113905 -21; voice 014; mark 9; sound; awaits -1024
                DWARVEN_FIGHTER, 5,  arrow 115271 -182692 -1445; voice 014; mark 9; sound; awaits -1024
                MALE_SOLDIER,    5,  arrow -118132 42788 723; voice 014; mark 9; sound; awaits -1024
                FEMALE_SOLDIER,  5,  arrow -118132 42788 723; voice 014; mark 9; sound; awaits -1024
                WARRIOR,         5,  voice 014; mark 9; sound; awaits -1024
                MAGE,            5,  awaits
                MAGE,            6,  voice 020; mark 24; sound; awaits -134217728
                FIGHTER,         6,  voice 020; mark 24; sound; awaits -134217728
                MAGE,            7,  arrow -84981 244764 -3726; voice 019; mark 11; sound; awaits 268435456
                ELVEN_MAGE,      7,  arrow 45701 52459 -2796; voice 019; mark 11; sound; awaits 268435456
                DARK_MAGE,       7,  arrow 10344 14445 -4242; voice 019; mark 11; sound; awaits 268435456
                ORC_MAGE,        7,  arrow -46225 -113312 -21; voice 019; mark 11; sound; awaits 268435456
                FIGHTER,         7,  awaits 268435456
                FIGHTER,         8,  ''
                FIGHTER,         9,  voice 021; mark 25; sound; awaits 536870912
                ELVEN_FIGHTER,   9,  awaits 536870912
                FIGHTER,         10, voice 030; mark 27; sound; awaits 1073741824
                ORC_FIGHTER,     10, voice 030; mark 27; sound; awaits 1073741824
                ORC_MAGE,        10, voice 030; mark 27; sound; awaits 1073741824
                WARRIOR,         10, voice 030; mark 27; sound; awaits 1073741824
                MAGE,            10, voice 021; mark 25; sound; awaits 1073741824
                ELVEN_FIGHTER,   10, voice 021; mark 25; sound; awaits 1073741824
                ELVEN_MAGE,      10, voice 021; mark 25; sound; awaits 1073741824
                DARK_FIGHTER,    10, voice 021; mark 25; sound; awaits 1073741824
                DARK_MAGE,       10, voice 021; mark 25; sound; awaits 1073741824
                DWARVEN_FIGHTER, 10, voice 021; mark 25; sound; awaits 1073741824
                MALE_SOLDIER,    10, voice 021; mark 25; sound; awaits 1073741824
                FEMALE_SOLDIER,  10, voice 021; mark 25; sound; awaits 1073741824
                ORC_FIGHTER,     12, voice 021; mark 25; sound; awaits 67108864
                ORC_MAGE,        12, voice 021; mark 25; sound; awaits 67108864
                MAGE,            12, awaits 67108864
                MAGE,            15, mark 17; sound; awaits 4096
                WARRIOR,         35, voice 023; mark 15; sound; awaits 32
                TROOPER,         35, awaits 32
                WARRIOR,         36, mark 30; sound; awaits 16384
                TROOPER,         39, voice 028; mark 15; sound; awaits 64
                WARDER,          39, voice 028; mark 15; sound; awaits 64
                BERSERKER,       39, awaits 64
                MALE_SOLDIER,    39, awaits 64
                WARRIOR,         39, ''
                GLADIATOR,       61, mark 31; sound; awaits 128
                GLADIATOR,       73, mark 32; sound; awaits 33554432
                DUELIST,         74, ''
                DUELIST,         75, voice 024; mark 16; sound; awaits 32768
                DUELIST,         76, ''
                """;

        @ParameterizedTest(name = "{0} at level {1}")
        @CsvSource(textBlock = HINTS)
        void level_shouldBringItsHint(PlayerClass of, int level, String expected) {
            is(of, level - 1);
            enter();
            told.clear();

            grow(level);

            assertTold(expected);
        }

        /** Its page is about the lost power of the Kamael. */
        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({"DOOMBRINGER, mark 29; sound", "DUELIST, ''"})
        void level76_shouldBringTheHint_toAKamaelWhoHasHelpedTheMaestro(PlayerClass of, String expected) {
            completed.add(Q00234_FatesWhisper.class);
            is(of, 74);

            grow(75);
            assertTold("awaits 32768");
            grow(76);
            assertTold(expected);
        }

        /** The script is told of both when the player has the second already. */
        @ParameterizedTest(name = "{0} at level {1} and the next")
        @CsvSource({
            "FIGHTER, 5, arrow -83020 242553 -3718; voice 014; mark 9; sound; awaits -1024; "
                    + "voice 020; mark 24; sound; awaits -1024 -134217728",
            "DUELIST, 17, mark 13; sound; awaits 16777216; window tw-gludio; sound; arrow -13900 123822 -3112",
            "DUELIST, 18, mark 13; sound; awaits 16777216; window tw-gludio; sound; arrow -13900 123822 -3112"
        })
        void level_shouldBringWhatBelongsToIt_whenTwoComeAtOnce(PlayerClass of, int level, String expected) {
            is(of, level - 1);
            enter();
            told.clear();

            when(player.getLevel()).thenReturn(level + 1);
            players.changeLevel(player, level);
            players.changeLevel(player, level + 1);

            assertTold(expected);
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "FIGHTER, 1024, arrow -83020 242553 -3718; voice 014; mark 9; sound; awaits 134217728",
            "MAGE, 1024, awaits 134217728",
            "MAGE, 134217728, voice 020; mark 24; sound; awaits 2048",
            "FIGHTER, 2048, awaits 268435456",
            "FIGHTER, 268435456, voice 021; mark 25; sound; awaits 536870912",
            "MAGE, 536870912, voice 021; mark 25; sound; awaits 1073741824",
            "ORC_MAGE, 1073741824, voice 021; mark 25; sound; awaits 67108864",
            "MAGE, 67108864, mark 17; sound; awaits 4096",
            "MAGE, 4096, mark 13; sound; awaits 16777216",
            "WARRIOR, 16777216, voice 023; mark 15; sound; awaits 32",
            "WARRIOR, 32, mark 30; sound; awaits 16384",
            "WARRIOR, 16384, awaits 64",
            "TROOPER, 16384, voice 028; mark 15; sound; awaits 64",
            "WARRIOR, 64, mark 31; sound; awaits 128",
            "WARRIOR, 128, mark 32; sound; awaits 33554432",
            "WARRIOR, 33554432, voice 024; mark 16; sound; awaits 32768",
            "WARRIOR, 32768, ''"
        })
        void report_shouldBringTheSameHint(PlayerClass of, int number, String expected) {
            is(of, 40);
            enter();

            report(number);

            assertTold(expected);
        }

        @ParameterizedTest(name = "{0} is done, number {1}")
        @CsvSource({
            "Q00128_PailakaSongOfIceAndFire, 32, awaits 16384",
            "Q00129_PailakaDevilsLegacy, 64, awaits 128",
            "Q00144_PailakaInjuredDragon, 128, awaits 33554432",
            "Q00234_FatesWhisper, 33554432, awaits 32768",
            "Q00234_FatesWhisper, 32768, ''"
        })
        void hintOfAQuest_shouldKnowThatItIsDone(String quest, int number, String expected) throws Exception {
            is(PlayerClass.DUELIST, 78);
            started.add(Q00234_FatesWhisper.class);
            completed.add(classOf(quest));

            report(number);

            assertTold(expected);
        }

        private static Class<?> classOf(String quest) throws ClassNotFoundException {
            return Class.forName("app.l2nx.highfive.scripts.quests." + quest + "." + quest);
        }

        @ParameterizedTest(name = "level {0}: {2}")
        @CsvSource({
            "18, Q10276_MutatedKaneusGludio, tw-gludio, -13900 123822 -3112, 33, 'mark 13; sound; awaits 16777216; '",
            "28, Q10277_MutatedKaneusDion, tw-dion, 18199 146081 -3080, 33, ''",
            "38, Q10278_MutatedKaneusHeine, tw-heine, 108384 221563 -3592, 33, ''",
            "48, Q10279_MutatedKaneusOren, tw-oren, 81023 56456 -1552, 33, ''",
            "58, Q10280_MutatedKaneusSchuttgart, tw-schuttgart, 85868 -142164 -1342, 33, ''",
            "68, Q10281_MutatedKaneusRune, tw-rune, 42596 -47988 -800, 33, ''",
            "79, Q00192_SevenSignsSeriesOfDoubt, tutorial-ss-79, 81655 54736 -1509, 34, ''",
            "81, Q10292_SevenSignsGirlOfDoubt, tutorial-ss-81, 146995 23755 -1984, 34, ''"
        })
        void letter_shouldWaitForItsQuest(int level, String quest, String letter, String place, int mark, String hint)
                throws Exception {
            final String opened = hint + "window " + letter + "; sound; arrow " + place;
            final String shown = "mark " + mark + "; sound";
            is(PlayerClass.DUELIST, level - 1);
            enter();

            grow(level);
            assertTold(opened);
            comeBack();
            assertTold("");

            started.add(classOf(quest));
            grow(level);
            assertTold(opened);
            comeBack();
            assertTold(shown);
            press(33);
            assertTold(mark == 33 ? "window " + letter : "");
            press(34);
            assertTold(mark == 34 ? "window " + letter : "");

            is(PlayerClass.DUELIST, level + 1);
            press(mark);
            assertTold("window " + letter);
            comeBack();
            assertTold("");
            press(33);
            press(34);
            assertTold("");

            started.clear();
            completed.add(classOf(quest));
            is(PlayerClass.DUELIST, level);
            comeBack();
            assertTold("");
            grow(level);
            assertTold(hint.replaceAll("; $", ""));
        }

        @ParameterizedTest(name = "war {0}, for {1}: {2}")
        @CsvSource({
            "true, 81, journal 717 1; milestone",
            "true, 89, journal 725 1; milestone",
            "true, 0, ''",
            "false, 81, ''"
        })
        void entry_shouldRemindAFighterOfTheWar(boolean on, int territory, String expected) {
            when(wars.isOn()).thenReturn(on);
            when(wars.territoryOf(player)).thenReturn(territory);
            is(PlayerClass.DUELIST, 80);

            enter();
            assertTold(expected);

            is(PlayerClass.DUELIST, 5);
            enter();
            assertTold("awaits");
        }

        @ParameterizedTest(name = "{0} presses {1}")
        @CsvSource({
            "FIGHTER, 9, tutorial-fighter-017",
            "ELVEN_FIGHTER, 9, tutorial-fighter-017",
            "DARK_FIGHTER, 9, tutorial-fighter-017",
            "DWARVEN_FIGHTER, 9, tutorial-fighter-dwarf-017",
            "ORC_FIGHTER, 9, tutorial-fighter-orc-017",
            "MALE_SOLDIER, 9, tutorial-kamael-017",
            "MAGE, 9, ",
            "MAGE, 11, tutorial-mage-020",
            "FIGHTER, 11, tutorial-mage-020",
            "ELVEN_MAGE, 11, tutorial-mage-elf-020",
            "DARK_MAGE, 11, tutorial-mage-elf-020",
            "ORC_MAGE, 11, tutorial-mage-orc-020",
            "DWARVEN_FIGHTER, 11, ",
            "MALE_SOLDIER, 11, ",
            "WARRIOR, 15, tutorial-28",
            "TROOPER, 15, tutorial-28a",
            "WARDER, 15, tutorial-28b",
            "BERSERKER, 15, ",
            "FIGHTER, 24, tutorial-newbie-003a",
            "ELVEN_MAGE, 24, tutorial-newbie-003b",
            "DARK_MAGE, 24, tutorial-newbie-003c",
            "ORC_MAGE, 24, tutorial-newbie-003d",
            "DWARVEN_FIGHTER, 24, tutorial-newbie-003e",
            "FEMALE_SOLDIER, 24, tutorial-newbie-003f",
            "FIGHTER, 27, tutorial-newbie-002h",
            "ORC_FIGHTER, 27, tutorial-newbie-002h",
            "ORC_MAGE, 27, tutorial-newbie-002h",
            "WARRIOR, 27, ",
            "MAGE, 27, "
        })
        void mark_shouldOpenThePageOfTheKind(PlayerClass of, int mark, String expected) {
            is(of, 20);

            press(mark);

            assertTold(expected == null ? "" : "window " + expected);
        }
    }

    @Nested
    class ClassTransfers {
        @ParameterizedTest(name = "{1} on {0}: {2}")
        @CsvSource({
            "22a, 1, 22wg", "22a, 2, 22w", "22, 3, 22ap", "22, 4, 22ad", "22b, 5, 22bt", "22b, 6, 22bh",
            "22c, 7, 22cs", "22c, 8, 22cn", "22c, 9, 22cw", "22d, 10, 22db", "22d, 11, 22dp", "22e, 12, 22et",
            "22e, 13, 22es", "22f, 14, 22fp", "22f, 15, 22fs", "22g, 16, 22gs", "22g, 17, 22ge", "22k, 18, 22ko",
            "22k, 19, 22kw", "22n, 20, 22ns", "22n, 21, 22nb", "22o, 22, 22oa", "22o, 23, 22op", "22p, 24, 22ps",
            "22p, 25, 22pp", "28, 27, 29", "29, 28, 28", "28a, 32, 22qa", "28b, 34, 22qd"
        })
        void link_shouldOpenItsPage(String from, String link, String expected) {
            is(PlayerClass.WARRIOR, 40);

            follow("tutorial-" + from, link);

            assertTold("window tutorial-" + expected);
        }

        @ParameterizedTest(name = "{0} follows {2} on {1}")
        @CsvSource({
            "WARRIOR, 28, 26, 22a",
            "KNIGHT, 28, 26, 22",
            "ROGUE, 28, 26, 22b",
            "WIZARD, 28, 26, 22c",
            "CLERIC, 28, 26, 22d",
            "ELVEN_KNIGHT, 28, 26, 22e",
            "ELVEN_SCOUT, 28, 26, 22f",
            "ELVEN_WIZARD, 28, 26, 22g",
            "ORACLE, 28, 26, 22h",
            "ORC_RAIDER, 28, 26, 22i",
            "ORC_MONK, 28, 26, 22j",
            "ORC_SHAMAN, 28, 26, 22k",
            "SCAVENGER, 28, 26, 22l",
            "ARTISAN, 28, 26, 22m",
            "PALUS_KNIGHT, 28, 26, 22n",
            "ASSASSIN, 28, 26, 22o",
            "DARK_WIZARD, 28, 26, 22p",
            "SHILLIEN_ORACLE, 28, 26, 22q",
            "FIGHTER, 28, 26, 22qe",
            "GLADIATOR, 28, 26, 22qe",
            "TROOPER, 28a, 33, 22qb",
            "TROOPER, 22qa, 31, 28a",
            "WARDER, 28b, 33, 22qc",
            "WARDER, 22qd, 31, 28b",
            "BERSERKER, 28a, 33, ",
            "BERSERKER, 22qa, 31, "
        })
        void link_shouldOpenThePageOfTheClass(PlayerClass of, String from, String link, String expected) {
            is(of, 40);

            follow("tutorial-" + from, link);

            assertTold(expected == null ? "" : "window tutorial-" + expected);
        }

        /** Nobody is led to a page that does not open or to a link nothing answers. */
        @ParameterizedTest
        @EnumSource(
                names = {
                    "WARRIOR",
                    "KNIGHT",
                    "WIZARD",
                    "ASSASSIN",
                    "ORC_SHAMAN",
                    "ARTISAN",
                    "GLADIATOR",
                    "TROOPER",
                    "WARDER"
                })
        void everyLink_shouldBeAnswered_onEveryPageThatFollows(PlayerClass of) {
            is(of, 40);
            press(15);
            final Set<String> seen = new HashSet<>(Set.of(window));
            final Deque<String> open = new ArrayDeque<>(seen);
            while (!open.isEmpty()) {
                final String from = open.remove();
                for (String link : linksOf(from)) {
                    told.clear();
                    follow(from, link);
                    assertThat(told).as(link + " on " + from).isNotEmpty();
                    if ((window != null) && seen.add(window)) {
                        open.add(window);
                    }
                }
            }
        }
    }

    @Nested
    class Setting {
        @Test
        void register_shouldReactToNothing_whileTheTutorialIsSkipped() {
            try (ChangedSetting<TutorialSettings> _ =
                    ChangedSetting.of(GameSettings.TUTORIAL, new TutorialSettings(true))) {
                play.close();
                setUp();
            }

            is(PlayerClass.FIGHTER, 1);
            enter();
            play.pass(FIRST_PAGE);
            grow(5);
            press(1);
            report(1);
            sitDown();
            pickUp(ADENA);
            play.firstTalk(player, play.npc(30009));
            play.firstTalk(player, play.npc(30008));
            slayAGremlin();

            assertTold("");
        }
    }
}
