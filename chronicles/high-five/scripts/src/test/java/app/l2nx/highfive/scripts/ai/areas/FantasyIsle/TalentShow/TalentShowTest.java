/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.FantasyIsle.TalentShow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MusicPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TalentShowTest {
    private static final int HOST = 32433;
    private static final int LEYLA_MIRA = 32431;
    private static final int SINGER = 32432;
    private static final int[] CIRCUS = {32442, 32443, 32444, 32445, 32446};
    private static final int[] ACROBATS = {32439, 32440, 32441};
    private static final int[] STAFF = {32424, 32425, 32426, 32427, 32428};

    private static final Duration STEP = Duration.ofMillis(100);
    /** The clock of the test begins at midnight of the game. */
    private static final Duration UNTIL_HALF_PAST_EIGHT = Duration.ofMinutes(205);

    private static final Duration WHOLE_SHOW = Duration.ofMinutes(8);

    static final List<String> ROUNDS = List.of("""
                3.0 -56546 -56384
                4.2 -56597 -56384
                5.4 -56596 -56428
                6.6 -56593 -56474
                7.6 -56542 -56474
                8.6 -56493 -56473
                10.6 -56495 -56425
                14.6 -56546 -56384
                """, """
                3.0 -56550 -56291
                4.2 -56601 -56293
                5.4 -56603 -56247
                6.6 -56605 -56203
                7.6 -56553 -56202
                8.7 -56504 -56200
                10.7 -56503 -56243
                14.7 -56550 -56291
                """, """
                3.0 -56500 -56290
                4.2 -56551 -56313
                5.4 -56601 -56293
                6.6 -56651 -56294
                7.8 -56653 -56250
                9.0 -56654 -56204
                10.2 -56605 -56203
                11.4 -56554 -56202
                12.6 -56503 -56200
                13.8 -56502 -56244
                14.7 -56500 -56290
                """, """
                3.0 -56495 -56381
                4.2 -56548 -56383
                5.4 -56597 -56383
                6.6 -56643 -56385
                7.8 -56639 -56436
                9.0 -56639 -56473
                10.2 -56589 -56473
                11.4 -56541 -56473
                12.6 -56496 -56473
                13.8 -56496 -56429
                14.7 -56495 -56381
                """, """
                3.5 -56549 -56335
                4.5 -56599 -56337
                6.5 -56649 -56341
                32.5 -56600 -56341
                33.5 -56553 -56341
                34.5 -56508 -56331
                42.5 -56599 -56337
                """, """
                4.0 -56595 -56428
                5.0 -56596 -56383
                6.0 -56648 -56384
                7.0 -56645 -56429
                8.0 -56644 -56475
                9.0 -56595 -56473
                10.0 -56542 -56473
                11.0 -56492 -56472
                12.2 -56495 -56426
                14.2 -56540 -56426
                17.2 -56595 -56428
                """, """
                4.0 -56603 -56249
                5.0 -56601 -56294
                6.0 -56651 -56295
                7.0 -56653 -56248
                8.0 -56605 -56203
                9.0 -56554 -56202
                10.0 -56504 -56201
                11.0 -56502 -56247
                12.2 -56549 -56248
                14.2 -56549 -56248
                17.2 -56603 -56249
                """, """
                3.0 -56493 -56426
                4.0 -56497 -56381
                5.2 -56544 -56381
                6.4 -56596 -56383
                7.6 -56594 -56428
                8.5 -56645 -56429
                9.7 -56647 -56384
                10.9 -56649 -56362
                20.1 -56654 -56429
                21.3 -56644 -56474
                22.2 -56593 -56473
                23.3 -56543 -56472
                24.5 -56491 -56471
                25.7 -56493 -56426
                """, """
                3.0 -56505 -56246
                4.0 -56504 -56291
                5.2 -56550 -56291
                6.4 -56600 -56292
                7.6 -56603 -56248
                8.5 -56653 -56249
                9.7 -56651 -56294
                10.9 -56650 -56316
                20.1 -56660 -56250
                21.3 -56656 -56205
                22.2 -56606 -56204
                23.3 -56554 -56203
                24.5 -56506 -56203
                25.7 -56505 -56246
                """);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Movements movements = mock(Movements.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final Map<Npc, Performer> cast = new LinkedHashMap<>();
    private MockedStatic<Replication> replication;
    private ScriptPlay play;
    private Duration now = Duration.ZERO;

    private static final class Performer {
        private final int npcId;
        private final String place;
        private final Duration cameAt;
        private Duration goneAt;
        private final List<String> acts = new ArrayList<>();

        private Performer(int npcId, String place, Duration cameAt) {
            this.npcId = npcId;
            this.place = place;
            this.cameAt = cameAt;
        }
    }

    @BeforeEach
    void setUp() {
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Npc npc = play.npc(call.getArgument(0));
            Lives.begin(npc);
            cast.put(npc, new Performer(npc.getId(), textOf(call.getArgument(1)), now));
            return npc;
        });
        doAnswer(call -> {
                    final Npc npc = call.getArgument(0);
                    cast.get(npc).goneAt = now;
                    when(npc.isDecayed()).thenReturn(true);
                    Lives.end(npc);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        doAnswer(call -> note(call.getArgument(0), "walks to " + textOf(call.getArgument(1))))
                .when(movements)
                .moveTo(any(), any());
        doAnswer(call -> note(call.getArgument(0), "shouts " + call.<NpcStringId>getArgument(1)))
                .when(speech)
                .shout(any(), any(NpcStringId.class));
        replication = mockStatic(Replication.class);
        replication
                .when(() -> Replication.emit(any(Npc.class), any(GestureShown.class)))
                .then(call -> note(
                        call.getArgument(0),
                        "gesture " + call.<GestureShown>getArgument(1).gesture()));
        replication
                .when(() -> Replication.emit(any(Npc.class), any(MusicPlayed.class)))
                .then(call -> note(
                        call.getArgument(0),
                        "music " + call.<MusicPlayed>getArgument(1).file()));

        play = new ScriptPlay(new TalentShow(movements, spawns, speech, ScriptPlay.timers()));
        play.start();
    }

    @AfterEach
    void close() {
        play.close();
        replication.close();
    }

    @Test
    void show_shouldBeginAtHalfPastEight_ofEachDayOfTheGame() {
        pass(UNTIL_HALF_PAST_EIGHT.minus(STEP));
        assertThat(cast).as("before the evening").isEmpty();
        final List<String> first = playTheShow();
        cast.clear();

        pass(Duration.ofHours(4).minus(WHOLE_SHOW).minus(STEP));
        assertThat(cast).as("before the next evening").isEmpty();
        final List<String> second = playTheShow();

        assertThat(second).isNotEmpty().isEqualTo(first);
    }

    @Test
    void host_shouldLeadThroughTheShow() {
        playTheFirstShow();

        assertThat(performers(HOST))
                .singleElement()
                .satisfies(host -> assertThat(host.acts)
                        .containsExactly(
                                "0.0 shouts HOW_COME_PEOPLE_ARE_NOT_HERE_WE_ARE_ABOUT_TO_START_THE_SHOW_HMM",
                                "30.0 shouts UGH_I_HAVE_BUTTERFLIES_IN_MY_STOMACH_THE_SHOW_STARTS_SOON",
                                "31.0 shouts THANK_YOU_ALL_FOR_COMING_HERE_TONIGHT",
                                "37.0 shouts IT_IS_AN_HONOR_TO_HAVE_THE_SPECIAL_SHOW_TODAY",
                                "41.0 shouts FANTASY_ISLE_IS_FULLY_COMMITTED_TO_YOUR_HAPPINESS",
                                "46.0 shouts NOW_I_D_LIKE_TO_INTRODUCE_THE_MOST_BEAUTIFUL_SINGER_IN_ADEN_PLEASE_WELCOME_LEYLA_MIRA",
                                "49.0 shouts HERE_SHE_COMES",
                                "49.0 walks to -56511 -56647 -2008 36863",
                                "49.0 music NS22_F",
                                "264.0 shouts THANK_YOU_VERY_MUCH_LEYLA",
                                "264.0 walks to -56698 -56430 -2008 32768",
                                "271.0 shouts NOW_WE_RE_IN_FOR_A_REAL_TREAT",
                                "276.0 shouts JUST_BACK_FROM_THEIR_WORLD_TOUR_PUT_YOUR_HANDS_TOGETHER_FOR_THE_FANTASY_ISLE_CIRCUS",
                                "281.0 shouts COME_ON_EVERYONE",
                                "286.0 walks to -56483 -56665 -2034 32768",
                                "286.0 music TP05_F",
                                "386.0 shouts DID_YOU_LIKE_IT_THAT_WAS_SO_AMAZING",
                                "386.0 walks to -56698 -56430 -2008 32768",
                                "391.0 shouts NOW_WE_ALSO_INVITED_INDIVIDUALS_WITH_SPECIAL_TALENTS",
                                "396.0 shouts LET_S_WELCOME_THE_FIRST_PERSON_HERE",
                                "408.0 shouts OH",
                                "413.0 shouts OKAY_NOW_HERE_COMES_THE_NEXT_PERSON_COME_ON_UP_PLEASE",
                                "418.0 shouts OH_IT_LOOKS_LIKE_SOMETHING_GREAT_IS_GOING_TO_HAPPEN_RIGHT",
                                "427.0 shouts OH_MY",
                                "432.0 shouts THAT_S_G_GREAT_NOW_HERE_COMES_THE_LAST_PERSON",
                                "445.0 shouts NOW_THIS_IS_THE_END_OF_TODAY_S_SHOW",
                                "450.0 shouts HOW_WAS_IT_I_HOPE_YOU_ALL_ENJOYED_IT",
                                "450.4 walks to -56702 -56340 -2008 32768",
                                "453.2 walks to -56730 -56340 -2008 0",
                                "455.0 shouts PLEASE_REMEMBER_THAT_FANTASY_ISLE_IS_ALWAYS_PLANNING_A_LOT_OF_GREAT_SHOWS_FOR_YOU",
                                "460.0 shouts WELL_I_WISH_I_COULD_CONTINUE_ALL_NIGHT_LONG_BUT_THIS_IS_IT_FOR_TODAY_THANK_YOU",
                                "465.4 walks to -56702 -56340 -2008 0",
                                "467.2 walks to -56730 -56340 -2008 32768"));
    }

    @Test
    void everybody_shouldComeToTheirPlace_andLeaveInTime() {
        assertThat(playTheFirstShow())
                .containsExactly(
                        "0.0 to 471.3: 32433 at -56698 -56430 -2008 32768",
                        "49.0 to 273.0: 32431 at -56344 -56328 -2008 32768",
                        "49.0 to 273.0: 32432 at -56552 -56245 -2008 36863",
                        "49.0 to 273.0: 32432 at -56546 -56426 -2008 28672",
                        "49.0 to 273.0: 32432 at -56570 -56473 -2008 28672",
                        "49.0 to 273.0: 32432 at -56594 -56516 -2008 28672",
                        "49.0 to 273.0: 32432 at -56580 -56203 -2008 36863",
                        "49.0 to 273.0: 32432 at -56606 -56157 -2008 36863",
                        "286.0 to 387.0: 32442 at -56495 -56375 -2008 32768",
                        "286.0 to 387.0: 32442 at -56491 -56289 -2008 32768",
                        "286.0 to 387.0: 32443 at -56502 -56246 -2008 32768",
                        "286.0 to 387.0: 32443 at -56496 -56429 -2008 32768",
                        "286.0 to 387.0: 32444 at -56505 -56334 -2008 32768",
                        "286.0 to 387.0: 32445 at -56545 -56427 -2008 32768",
                        "286.0 to 387.0: 32445 at -56552 -56248 -2008 32768",
                        "286.0 to 387.0: 32446 at -56493 -56473 -2008 32768",
                        "286.0 to 387.0: 32446 at -56504 -56201 -2008 32768",
                        "401.0 to 450.0: 32439 at -56700 -56385 -2008 32768",
                        "418.0 to 450.0: 32440 at -56700 -56340 -2008 32768",
                        "437.0 to 450.0: 32441 at -56703 -56296 -2008 32768",
                        "450.4 to 471.3: 32424 at -56672 -56406 -2000 32768",
                        "450.4 to 471.3: 32425 at -56648 -56368 -2000 32768",
                        "450.4 to 471.3: 32426 at -56608 -56338 -2000 32768",
                        "450.4 to 471.3: 32427 at -56652 -56307 -2000 32768",
                        "450.4 to 471.3: 32428 at -56672 -56272 -2000 32768");
    }

    @Test
    void singers_shouldGestureEverySixSeconds_untilTheyWalkAway() {
        playTheFirstShow();

        final List<String> song = Stream.concat(
                        IntStream.rangeClosed(1, 35).mapToObj(verse -> 6 * verse + ".0 gesture 1"),
                        Stream.of("215.0 walks to -56594 -56064 -2008 32768"))
                .toList();
        assertThat(performers(SINGER))
                .hasSize(6)
                .allSatisfy(singer -> assertThat(singer.acts).isEqualTo(song));
        assertThat(performers(LEYLA_MIRA))
                .singleElement()
                .satisfies(leyla -> assertThat(leyla.acts)
                        .startsWith("0.0 walks to -56657 -56338 -2008 33102")
                        .endsWith(song.toArray(String[]::new))
                        .hasSize(1 + song.size()));
    }

    @ParameterizedTest
    @FieldSource("ROUNDS")
    void circus_shouldWalkItsRounds(String round) {
        playTheFirstShow();

        final List<String> walks = round.lines()
                .map(line -> line.replaceFirst(" ", " walks to ") + " -2008 0")
                .toList();
        assertThat(performers(CIRCUS).get(ROUNDS.indexOf(round)).acts)
                .startsWith(walks.toArray(String[]::new))
                .contains("100.0 walks to -56343 -56330 -2008 32768");
    }

    @Test
    void circus_shouldGoOnWithItsRound_afterItWasSentAway() {
        playTheFirstShow();

        assertThat(performers(CIRCUS).getFirst().acts)
                .endsWith("100.0 walks to -56343 -56330 -2008 32768", "100.4 walks to -56542 -56474 -2008 0");
    }

    @Test
    void acrobats_shouldGestureOnce() {
        playTheFirstShow();

        assertThat(performers(ACROBATS))
                .hasSize(3)
                .allSatisfy(acrobat -> assertThat(acrobat.acts).containsExactly("2.0 gesture 1"));
    }

    @Test
    void staff_shouldGestureAndSayGoodbye() {
        playTheFirstShow();

        assertThat(performers(STAFF))
                .hasSize(5)
                .allSatisfy(one -> assertThat(one.acts)
                        .containsExactly(
                                "5.5 gesture 1", "12.5 gesture 1", "19.7 shouts WE_LOVE_YOU", "19.7 gesture 1"));
    }

    private List<String> playTheFirstShow() {
        pass(UNTIL_HALF_PAST_EIGHT.minus(STEP));
        return playTheShow();
    }

    private List<String> playTheShow() {
        pass(STEP);
        final Duration begin = now;
        // Every timer at its own time: one leap would run a repeated one once.
        while (now.minus(begin).compareTo(WHOLE_SHOW) < 0) {
            pass(STEP);
        }
        return cast.values().stream()
                .map(performer -> "%s to %s: %d at %s"
                        .formatted(
                                seconds(performer.cameAt.minus(begin)),
                                performer.goneAt == null ? "the end" : seconds(performer.goneAt.minus(begin)),
                                performer.npcId,
                                performer.place))
                .toList();
    }

    private void pass(Duration time) {
        now = now.plus(time);
        play.pass(time);
    }

    private List<Performer> performers(int... npcIds) {
        return cast.values().stream()
                .filter(performer -> IntStream.of(npcIds).anyMatch(id -> id == performer.npcId))
                .toList();
    }

    private Object note(Npc npc, String act) {
        final Performer performer = cast.get(npc);
        performer.acts.add(seconds(now.minus(performer.cameAt)) + " " + act);
        return null;
    }

    private static String textOf(Location place) {
        return "%d %d %d %d".formatted(place.getX(), place.getY(), place.getZ(), place.getHeading());
    }

    private static String seconds(Duration time) {
        return String.format(Locale.ROOT, "%.1f", time.toMillis() / 1000.0);
    }
}
