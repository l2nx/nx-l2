/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.events.SavingSanta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.AccountValues;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Messages;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.events.RunningEvent;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Fighters;
import app.l2nx.highfive.world.spawn.Spawns;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SavingSantaTest {
    private static final int HELPER = 31863;
    private static final int TREE = 13007;
    private static final int THOMAS = 13183;
    private static final int SANTA = 104;
    private static final int SLED = 105;
    private static final int ADENA = 57;
    private static final int CHRISTMAS_TREE = 5560;
    private static final int TICKET = 20107;
    private static final int BETTER_TICKET = 20108;
    private static final int CALL = 6116;
    private static final int CHOICE = 6100;
    private static final int CHRISTMAS_FESTIVAL = 23017;
    private static final MessageKey NOT_RESCUED =
            MessageKey.YOU_DID_NOT_RESCUE_SANTA_AND_THOMAS_D_TURKEY_HAS_DISAPPEARED;
    private static final NpcStringId FIRST_BOAST = NpcStringId.IT_S_HURTING_I_M_IN_PAIN_WHAT_CAN_I_DO_FOR_THE_PAIN;

    private final AccountValues accountValues = mock(AccountValues.class);
    private final Fighters fighters = mock(Fighters.class);
    private final Bag bag = new Bag();
    private final Casting casting = mock(Casting.class);
    private final Messages messages = mock(Messages.class);
    private final Neighbours neighbours = mock(Neighbours.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final Life event = Lives.begin();
    private int roll;
    private FixedClockBinding clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = new RandomGenerator() {
            @Override
            public long nextLong() {
                return 0;
            }

            @Override
            public int nextInt(int bound) {
                return Math.min(roll, bound - 1);
            }

            @Override
            public int nextInt(int origin, int bound) {
                return origin + nextInt(bound - origin);
            }
        };
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        play = new ScriptPlay(new SavingSanta(
                accountValues,
                RunningEvent.since(Instant.EPOCH, event),
                fighters,
                bag,
                casting,
                messages,
                neighbours,
                spawns,
                speech,
                ScriptPlay.timers()));
        player = play.player();
        // As on the server: who is sent away has lived.
        doAnswer(call -> {
                    Lives.end(call.<Npc>getArgument(0));
                    return null;
                })
                .when(spawns)
                .despawn(any());
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    private void click(String link) {
        play.click(player, HELPER, link);
    }

    @Nested
    class TheOffers {
        private String shown(String link) throws IOException {
            play.write(
                    "savingsanta-offer.htm",
                    Files.readString(Path.of("data/scripts/events/SavingSanta/savingsanta-offer.htm")));
            clearInvocations(player);
            click(link);
            final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.captor();
            verify(player).showHtml(page.capture());
            return page.getValue().getHtml();
        }

        @Test
        void tree_shouldBeOffered_withEachPartOfItsCost() throws IOException {
            bag.with(5556, 4).with(5557, 3).with(5558, 12).with(5559, 1);

            final String withTooFewBeads = shown("Tree");
            bag.with(5557, 1);
            final String withAll = shown("Tree");

            assertThat(withTooFewBeads)
                    .contains(
                            "<font color=LEVEL>Christmas Tree</font>",
                            "src=\"Icon.etc_x_mas_tree_i00\"",
                            "<td>Star Ornament</td><td width=40>4</td><td width=40><font color=0FF000>OK</font>",
                            "<td>Bead Ornament</td><td width=40>3</td><td width=40><font color=8ae2ffb>NO</font>",
                            "<td>Fir Tree Branch</td><td width=40>12</td><td width=40><font color=0FF000>OK</font>",
                            "<td>Flower Pot</td><td width=40>1</td><td width=40><font color=0FF000>OK</font>",
                            "You do not have enough items.")
                    .doesNotContain("buyTree", "%");
            assertThat(withAll)
                    .contains("<button value=\"Get the tree\" action=\"bypass -h Script SavingSanta buyTree\"")
                    .doesNotContain("You do not have enough", "%");
        }

        @ParameterizedTest(name = "{0}: {2} {3}")
        @CsvSource({
            "SantaHat, buyHat, 10, Christmas Tree, 5560, Santa's Hat, items",
            "SavingSantaHat, buySavingHat, 50000, Adena, 57, Saving Santa's Hat, Adena"
        })
        void hat_shouldBeOffered(
                String link, String purchase, long price, String part, int itemId, String title, String currency)
                throws IOException {
            bag.with(itemId, price - 1);
            assertThat(shown(link))
                    .contains(
                            ">" + title + "<",
                            "src=\"Icon.Accessory_santas_cap_i00\"",
                            "<td>" + part + "</td><td width=40>" + (price - 1)
                                    + "</td><td width=40><font color=8ae2ffb>NO",
                            "You do not have enough " + currency + ".")
                    .doesNotContain(purchase);

            bag.with(itemId, 1);
            assertThat(shown(link))
                    .contains("<button value=\"Get the hat\" action=\"bypass -h Script SavingSanta " + purchase + "\"")
                    .doesNotContain("You do not have enough");
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({
            "buyTree, 5560, INCORRECT_ITEM_COUNT",
            "buyHat, 7836, INCORRECT_ITEM_COUNT",
            "buySavingHat, 20100, YOU_DO_NOT_HAVE_ENOUGH_ADENA"
        })
        void purchase_shouldTakeTheWholeCost_orNothing(String link, int goods, MessageKey refusal) {
            final Map<Integer, Integer> cost = switch (link) {
                case "buyTree" -> Map.of(5556, 4, 5557, 4, 5558, 10, 5559, 1);
                case "buyHat" -> Map.of(CHRISTMAS_TREE, 10);
                default -> Map.of(ADENA, 50_000);
            };
            cost.forEach(bag::with);

            click(link);
            assertThat(bag.content()).isEqualTo(Map.of(goods, 1L));
            verifyNoInteractions(messages);

            bag.takeAll(player, goods);
            cost.forEach(bag::with);
            final int missing = cost.keySet().iterator().next();
            bag.take(player, missing, 1);
            final Map<Integer, Long> before = bag.content();
            click(link);

            assertThat(bag.content()).isEqualTo(before);
            verify(messages).show(player, refusal);
            verify(player, times(2)).tell(QuestSound.ITEMSOUND_QUEST_MIDDLE.getEvent());
        }
    }

    @Nested
    class TheWeapons {
        @ParameterizedTest(name = "ticket {0}, better one {1}: {2}")
        @CsvSource({
            "0, 0, savingsanta-noweapon.htm",
            "1, 0, savingsanta-weapon.htm",
            "0, 1, savingsanta-weapon.htm",
            "1, 1, savingsanta-weapon.htm"
        })
        void getWeapon_shouldOpenAPage_byTheTickets(int tickets, int betterTickets, String page) {
            holdTickets(tickets, betterTickets);

            click("getWeapon");

            assertThat(play.pagesOf(player)).containsExactly(page);
        }

        private void holdTickets(int tickets, int betterTickets) {
            if (tickets > 0) {
                bag.with(TICKET, tickets);
            }
            if (betterTickets > 0) {
                bag.with(BETTER_TICKET, betterTickets);
            }
        }

        @ParameterizedTest(name = "weapon_{0}: {1}")
        @CsvSource({
            "1, 14621",
            "2, 14622",
            "3, 14625",
            "4, 14623",
            "5, 14624",
            "6, 14630",
            "7, 14631",
            "8, 14628",
            "9, 14627",
            "10, 14626",
            "11, 14674",
            "12, 14632",
            "13, 14634",
            "14, 14633"
        })
        void weapon_shouldBeThatOfTheLink(int number, int weapon) {
            holdTickets(1, 0);

            click("weapon_" + number);

            assertThat(bag.content()).isEqualTo(Map.of(weapon, 1L));
        }

        @ParameterizedTest(name = "roll {0}: +{1}")
        @CsvSource({"0, 4", "12, 16"})
        void ticket_shouldBringAWeapon_enchantedByChance(int rolled, int level) {
            holdTickets(1, 0);
            roll = rolled;

            click("weapon_1");

            assertThat(bag.enchantLevelOf(14621)).isEqualTo(level);
            verifyNoInteractions(messages);
        }

        @Test
        void betterTicket_shouldGoFirst_andBringTen() {
            holdTickets(1, 1);

            click("weapon_1");

            assertThat(bag.content()).isEqualTo(Map.of(TICKET, 1L, 14621, 1L));
            assertThat(bag.enchantLevelOf(14621)).isEqualTo(10);
            verifyNoInteractions(messages);
        }

        @Test
        void weapon_shouldNotCome_withoutATicket() {
            click("weapon_1");

            assertThat(bag.content()).isEmpty();
            assertThat(play.pagesOf(player)).containsExactly("savingsanta-noweapon.htm");
        }
    }

    @Nested
    class TheTree {
        @ParameterizedTest(name = "{0}, {1} beside it: {2}")
        @CsvSource({"59, -59, true", "-59, 59, true", "60, 0, false", "0, -60, false"})
        void tree_shouldBlessWhoStandsThere_everyNineSeconds(int x, int y, boolean blessed) {
            final Npc tree = play.npc(TREE);
            when(tree.getX()).thenReturn(1_000);
            when(tree.getY()).thenReturn(2_000);
            when(player.getX()).thenReturn(1_000 + x);
            when(player.getY()).thenReturn(2_000 + y);
            doAnswer(call -> {
                        call.<Consumer<Player>>getArgument(3).accept(player);
                        return null;
                    })
                    .when(neighbours)
                    .forEach(eq(tree), anyInt(), eq(Player.class), any());

            play.spawn(tree);
            play.pass(Duration.ofMillis(8_999));
            verifyNoInteractions(casting);
            play.pass(Duration.ofMillis(1));
            play.pass(Duration.ofSeconds(9));
            verify(casting, times(blessed ? 2 : 0)).strike(eq(tree), eq(player), skill(2139, 1));

            WorldLoopExtension.runInPass(() -> Lives.end(tree));
            clearInvocations(casting);
            play.pass(Duration.ofSeconds(9));
            verifyNoInteractions(casting);
        }
    }

    @Nested
    class Thomas {
        private final Npc thomas = mock(Npc.class);

        @BeforeEach
        void setUp() {
            when(spawns.spawn(eq(THOMAS), any())).thenReturn(thomas);
        }

        @Test
        void thomas_shouldComeEveryFourHours_forThirtyMinutes() {
            play.start();
            play.pass(Duration.ofMillis(999));
            verify(spawns, never()).spawn(anyInt(), any());

            play.pass(Duration.ofMillis(1));
            verify(spawns).spawn(THOMAS, new Location(117_935, -126_003, -2_585, 54_625));
            verify(messages).showToEverybody(MessageKey.THOMAS_D_TURKEY_HAS_APPEARED_PLEASE_SAVE_SANTA);

            passSeconds(30 * 60 - 1);
            verify(spawns, never()).despawn(thomas);
            verify(messages, never()).showToEverybody(NOT_RESCUED);
            passSeconds(1);
            verify(spawns).despawn(thomas);
            verify(messages).showToEverybody(NOT_RESCUED);
            clearInvocations(casting, speech);
            passSeconds((4 * 60 - 30) * 60 - 1);
            verifyNoInteractions(casting, speech);
            verify(spawns).spawn(anyInt(), any());

            passSeconds(1);
            verify(spawns, times(2)).spawn(eq(THOMAS), any());
            passSeconds(30 * 60);
            verify(spawns, times(2)).despawn(thomas);
        }

        @Test
        void thomas_shouldCallAndChoose_everySeventeenSeconds() {
            play.start();
            passSeconds(1);
            roll = 2;

            passSeconds(14);
            verifyNoInteractions(casting);
            passSeconds(1);
            verify(casting).cast(eq(thomas), skill(CALL, 1));
            verify(speech).say(thomas, NpcStringId.HAHAHAH_I_CAPTURED_SANTA_CLAUS_THERE_WILL_BE_NO_GIFTS_THIS_YEAR);
            passSeconds(3);
            verify(casting, never()).cast(eq(thomas), skill(CHOICE, 3));
            passSeconds(1);
            verify(casting).cast(eq(thomas), skill(CHOICE, 3));
            verify(speech, times(2)).say(eq(thomas), any());

            roll = 0;
            passSeconds(13);
            verify(casting, times(2)).cast(eq(thomas), skill(CALL, 1));
            verify(speech).say(thomas, FIRST_BOAST);
            passSeconds(4);
            verify(casting).cast(eq(thomas), skill(CHOICE, 1));
        }

        @Test
        void thomas_shouldStandSilent_whenTheEventEndsMeanwhile_andComeNoMore() {
            play.start();
            passSeconds(1);
            passSeconds(16);

            WorldLoopExtension.runInPass(() -> Lives.end(event));
            clearInvocations(casting, speech, messages);
            passSeconds(30 * 60 - 17);
            verify(spawns, never()).despawn(thomas);
            passSeconds(1);
            verify(spawns).despawn(thomas);
            verifyNoInteractions(casting, speech, messages);

            passSeconds(4 * 60 * 60);
            verify(spawns).spawn(anyInt(), any());
        }

        @Test
        void helper_shouldBless_untilThomasComes() {
            play.start();
            click("HolidayFestival");
            passSeconds(1);
            click("HolidayFestival");

            verify(casting).strike(eq(player), eq(player), skill(CHRISTMAS_FESTIVAL, 1));
            assertThat(play.pagesOf(player)).containsExactly("savingsanta-nobuff.htm");
        }
    }

    /** Thomas is there; with {@link #letHimChoose} he begins his choice, and three seconds later he answers. */
    private abstract class AtThomas {
        private static final int SCISSORS = 1;
        private static final int ROCK = 2;
        private static final int PAPER = 3;
        private static final int WINS = 23022;

        final Npc thomas = mock(Npc.class);
        final Npc sled = mock(Npc.class);
        final Map<Player, Integer> distances = new LinkedHashMap<>();
        private final Map<Player, Integer> choices = new HashMap<>();
        /** The effect the player is under: its level tells of so many wins. */
        final Map<Player, Integer> wins = new HashMap<>();

        private final Map<Integer, Player> inTheGame = new HashMap<>();
        private MockedStatic<World> world;
        MockedStatic<Replication> shown;

        @BeforeEach
        void meetThomas() {
            world = mockStatic(World.class, CALLS_REAL_METHODS);
            world.when(() -> World.getPlayer(anyInt())).thenAnswer(call -> inTheGame.get(call.<Integer>getArgument(0)));
            shown = mockStatic(Replication.class);
            when(spawns.spawn(eq(THOMAS), any())).thenReturn(thomas);
            when(spawns.spawn(eq(SLED), any())).thenReturn(sled);
            doAnswer(call -> {
                        distances.forEach((who, distance) -> {
                            if (distance <= call.<Integer>getArgument(1)) {
                                call.<Consumer<Player>>getArgument(3).accept(who);
                            }
                        });
                        return null;
                    })
                    .when(neighbours)
                    .forEach(eq(thomas), anyInt(), eq(Player.class), any());
            when(casting.levelOn(any(), eq(23019)))
                    .thenAnswer(call -> choices.getOrDefault(call.<Player>getArgument(0), 0));
            when(casting.levelOn(any(), eq(WINS)))
                    .thenAnswer(call -> wins.getOrDefault(call.<Player>getArgument(0), 0));
            doAnswer(call -> {
                        final SkillHolder skill = call.getArgument(2);
                        if (skill.getSkillId() == WINS) {
                            wins.put(call.getArgument(1), skill.getSkillLevel());
                        }
                        return null;
                    })
                    .when(casting)
                    .strike(any(), any(), any());
            doAnswer(call -> wins.remove(call.<Player>getArgument(0)))
                    .when(casting)
                    .end(any(), skill(WINS, 1));
            comeNear(player, 1, 600);
            play.start();
            passSeconds(1 + 15);
        }

        @AfterEach
        void leaveThomas() {
            shown.close();
            world.close();
        }

        final Player comeNear(Player who, int handle, int distance) {
            when(who.getObjectId()).thenReturn(handle);
            when(who.getAccountId()).thenReturn(new UUID(0, handle));
            WorldLoopExtension.runInPass(() -> Lives.begin(who));
            inTheGame.put(handle, who);
            distances.put(who, distance);
            return who;
        }

        final void leaveTheGame(Player who) {
            inTheGame.remove(who.getObjectId());
        }

        final void comeBack(Player who) {
            inTheGame.put(who.getObjectId(), who);
        }

        final void show(Player who, int choice) {
            choices.put(who, choice);
        }

        /** Rounds the player has no part in. */
        final void pause(int rounds) {
            show(player, 0);
            passSeconds(rounds * 17);
        }

        /** From his call to the begin of his choice. */
        final void letHimChoose(int choice) {
            passSeconds(3);
            roll = choice - 1;
            passSeconds(1);
            verify(casting, atLeastOnce()).cast(eq(thomas), skill(CHOICE, choice));
            roll = 0;
        }

        /** From the begin of his choice to his next call, with the answer in between. */
        final void letHimAnswer() {
            clearInvocations(speech);
            passSeconds(2);
            verifyNoInteractions(speech);
            passSeconds(1);
        }

        final void goOn() {
            passSeconds(10);
        }

        /** The player shows scissors, he shows paper. */
        final void winOneRound() {
            show(player, SCISSORS);
            letHimChoose(PAPER);
            letHimAnswer();
        }

        final void winThree() {
            for (int i = 0; i < 3; i++) {
                winOneRound();
                goOn();
            }
        }

        final void rescueSanta() {
            winThree();
            winOneRound();
        }
    }

    @Nested
    class TheGame extends AtThomas {
        @ParameterizedTest(name = "{0} against {1}: {2}")
        @CsvSource({
            "1, 1, drawn",
            "2, 2, drawn",
            "3, 3, drawn",
            "1, 3, won",
            "2, 1, won",
            "3, 2, won",
            "1, 2, lost",
            "2, 3, lost",
            "3, 1, lost"
        })
        void thomas_shouldAnswer_byTheTwoChoices(int ofThePlayer, int ofThomas, String outcome) {
            show(player, ofThePlayer);
            letHimChoose(ofThomas);

            letHimAnswer();

            verify(speech)
                    .say(
                            thomas,
                            switch (outcome) {
                                case "drawn" -> NpcStringId.OH_I_M_BORED;
                                case "won" -> NpcStringId.AH_OKAY;
                                default -> NpcStringId.NOW_THOSE_OF_YOU_WHO_LOST_GO_AWAY;
                            });
            verify(speech).say(any(), any());
            shown.verify(
                    () -> Replication.emit(player, SkillAnimationPlayed.of(player, 23022, 1, 3000)),
                    times(outcome.equals("won") ? 1 : 0));
            shown.verify(
                    () -> Replication.emit(player, SkillAnimationPlayed.of(player, 23023, 1, 3000)),
                    times(outcome.equals("lost") ? 1 : 0));
            verify(casting, times(outcome.equals("won") ? 1 : 0)).strike(eq(player), eq(player), skill(23022, 1));
            assertThat(wins).isEqualTo(outcome.equals("won") ? Map.of(player, 1) : Map.of());
        }

        @ParameterizedTest(name = "roll {0}: {1} and {2}")
        @CsvSource({
            "1, AGH_I_WASN_T_GOING_TO_DO_THAT, WHAT_A_BUNCH_OF_LOSERS",
            "2, YOU_RE_CURSED_OH_WHAT, WHAT_A_BUNCH_OF_LOSERS"
        })
        void thomas_shouldSayOneOfHisLines(int rolled, NpcStringId won, NpcStringId lost) {
            final Player loser = comeNear(play.player(), 2, 10);
            show(player, 1);
            show(loser, 2);
            letHimChoose(3);
            roll = rolled;

            letHimAnswer();

            verify(speech).say(thomas, won);
            verify(speech).say(thomas, lost);
        }

        @Test
        void choice_shouldCount_thatIsShownWhenThomasBeginsHis() {
            final Player late = comeNear(play.player(), 2, 10);
            final Player far = comeNear(play.player(), 3, 601);
            show(far, 1);
            show(player, 1);
            letHimChoose(3);
            show(late, 1);
            show(player, 2);

            letHimAnswer();

            verify(speech).say(thomas, NpcStringId.AH_OKAY);
            verify(speech).say(any(), any());
            verify(casting).strike(eq(player), eq(player), skill(23022, 1));
        }

        @Test
        void wins_shouldBeGone_forWhoIsAbsent_whenTheChoiceHasLost() {
            winOneRound();
            goOn();
            beAbsentWhenHeAnswers(2);

            winOneRound();

            verifyTwoFirstWins();
        }

        @ParameterizedTest(name = "scissors against {0}")
        @ValueSource(ints = {1, 3})
        void wins_shouldStayAsTheyAre_forWhoIsAbsent_whenTheChoiceHasDrawnOrWon(int ofThomas) {
            winOneRound();
            goOn();
            beAbsentWhenHeAnswers(ofThomas);
            assertThat(wins).containsEntry(player, 1);

            winOneRound();

            assertThat(wins).containsEntry(player, 2);
        }

        /** The player shows scissors. */
        private void beAbsentWhenHeAnswers(int ofThomas) {
            letHimChoose(ofThomas);
            leaveTheGame(player);
            letHimAnswer();
            verifyNoInteractions(speech);
            comeBack(player);
            goOn();
        }

        private void verifyTwoFirstWins() {
            verify(casting, times(2)).strike(eq(player), eq(player), skill(23022, 1));
            verify(casting, never()).strike(eq(player), eq(player), skill(23022, 2));
        }

        @Test
        void choice_shouldPlayTheNextRoundToo_whenItIsNotChanged() {
            winOneRound();
            goOn();
            letHimChoose(3);
            letHimAnswer();

            verify(casting).strike(eq(player), eq(player), skill(23022, 2));
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"after a loss", "when they run out"})
        void wins_shouldBeGone(String why) {
            winOneRound();
            goOn();
            if (why.equals("after a loss")) {
                show(player, 2);
                letHimChoose(3);
                letHimAnswer();
                goOn();
            } else {
                pause(7);
                wins.clear();
            }

            winOneRound();

            verifyTwoFirstWins();
        }

        @Test
        void wins_shouldCountOn_withinTwoMinutesOfTheLastOne() {
            winOneRound();
            goOn();
            pause(6);

            winOneRound();

            assertThat(wins).containsEntry(player, 2);
        }

        @Test
        void wins_shouldBelongToOneVisitOfThomas_whateverThePlayerShows() {
            wins.put(player, 3);

            winOneRound();

            assertThat(wins).containsEntry(player, 1);
            verify(messages, never()).showToEverybody(MessageKey.YOU_HAVE_DEFEATED_THOMAS_D_TURKEY_AND_RESCUED_SANTA);
        }

        @Test
        void effect_shouldEnd_onWhoStandsNearThomasWithoutWins() {
            final Player without = comeNear(play.player(), 2, 600);
            final Player far = comeNear(play.player(), 3, 601);
            winOneRound();
            goOn();
            wins.put(without, 3);
            wins.put(far, 3);
            show(player, 0);

            letHimChoose(3);

            assertThat(wins).isEqualTo(Map.of(player, 1, far, 3));
        }

        @Test
        void thirdWinInARow_shouldBringTheMistakeOfTheTurkey() {
            winOneRound();
            goOn();
            winOneRound();
            goOn();
            verify(casting, never()).strike(any(), any(), skill(23018, 1));

            winOneRound();

            verify(speech).say(thomas, NpcStringId.STOP_IT_NO_MORE_I_DID_IT_BECAUSE_I_WAS_TOO_LONELY);
            verify(casting).strike(eq(player), eq(player), skill(23018, 1));
        }

        @Test
        void round_shouldGoWithoutAnswer_whenTheEventEnds() {
            show(player, 1);
            letHimChoose(3);
            WorldLoopExtension.runInPass(() -> Lives.end(event));

            letHimAnswer();

            verifyNoInteractions(speech);
        }
    }

    @Nested
    class TheRescue extends AtThomas {
        @ParameterizedTest(name = "roll {0}: {1}")
        @CsvSource({"0, 20101", "90, 20101", "91, 20102"})
        void fourthWin_shouldRescueSanta(int rolled, int gift) {
            winThree();
            show(player, 1);
            letHimChoose(3);
            roll = rolled;
            letHimAnswer();

            verify(messages).showToEverybody(MessageKey.YOU_HAVE_DEFEATED_THOMAS_D_TURKEY_AND_RESCUED_SANTA);
            verify(speech)
                    .say(
                            thomas,
                            rolled == 0
                                    ? NpcStringId.I_HAVE_TO_RELEASE_SANTA_HOW_INFURIATING
                                    : NpcStringId.I_HATE_HAPPY_MERRY_CHRISTMAS);
            verify(spawns).despawn(thomas);
            assertThat(bag.content()).isEqualTo(Map.of(gift, 1L));
            assertThat(wins).as("they have brought Santa back").isEmpty();
            click("HolidayFestival");
            verify(casting).strike(eq(player), eq(player), skill(CHRISTMAS_FESTIVAL, 1));

            clearInvocations(speech);
            passSeconds(30 * 60);
            verifyNoInteractions(speech);
            verify(messages, never()).showToEverybody(NOT_RESCUED);
        }

        @Test
        void sled_shouldStandInThePlaceOfThomas_forTwelveSeconds() {
            rescueSanta();

            verify(spawns).spawn(SLED, new Location(117_935, -126_003, -2_585, 54_625));
            verify(speech)
                    .shout(sled, NpcStringId.MESSAGE_FROM_SANTA_CLAUS_MANY_BLESSINGS_TO_S1_WHO_SAVED_ME, "Player");
            verify(speech).say(sled, NpcStringId.OH_HO_HO_MERRY_CHRISTMAS);
            passSeconds(6);
            shown.verify(() -> Replication.emit(sled, GestureShown.of(sled, 1)), never());
            passSeconds(1);
            shown.verify(() -> Replication.emit(sled, GestureShown.of(sled, 1)));
            passSeconds(4);
            verify(spawns, never()).despawn(sled);
            passSeconds(1);
            verify(spawns).despawn(sled);
        }

        @Test
        void secondWinnerOfTheRound_shouldGetNoAnswer() {
            final Player second = comeNear(play.player(), 2, 10);
            show(second, 1);

            rescueSanta();

            assertThat(bag.content()).isEqualTo(Map.of(20_101, 1L));
            shown.verify(() -> Replication.emit(second, SkillAnimationPlayed.of(second, 23022, 4, 3000)), never());
        }
    }

    @Nested
    class TheVisits extends AtThomas {
        private static final CharacterValue REWARDED_AT = CharacterValue.named("SavingSanta", "rewardedAt");
        private static final int UNTIL_A_VISIT = 2 * 60;

        private final Npc santa = mock(Npc.class);
        private final List<Player> fighting = new ArrayList<>();
        private final Queue<LongConsumer> asked = new ArrayDeque<>();

        @BeforeEach
        void setUp() {
            when(spawns.spawn(eq(SANTA), any(), anyInt())).thenReturn(santa);
            doAnswer(call -> {
                        fighting.forEach(call.<Consumer<Player>>getArgument(0));
                        return null;
                    })
                    .when(fighters)
                    .visitPlayers(any());
            doAnswer(call -> asked.add(call.getArgument(2))).when(accountValues).findStored(any(), any(), any());
            when(player.getLevel()).thenReturn(20);
            when(player.getX()).thenReturn(1_000);
            when(player.getY()).thenReturn(2_000);
            when(player.getZ()).thenReturn(-300);
            when(player.getInstanceId()).thenReturn(7);
            fighting.add(player);
            rescueSanta();
            bag.takeAll(player, 20_101);
            clearInvocations(speech);
        }

        private void answer(long stored) {
            while (!asked.isEmpty()) {
                final LongConsumer answer = asked.remove();
                WorldLoopExtension.runInPass(() -> answer.accept(stored));
            }
        }

        private long hoursAgo(Duration time) {
            return WorldLoopExtension.<Long>callInPass(ClockBridge::wallMillis) - time.toMillis();
        }

        private void verifySantas(int times) {
            verify(spawns, times(times)).spawn(eq(SANTA), any(), anyInt());
        }

        @Test
        void santa_shouldComeTwoMinutesAfterTheRescue_withAGift() {
            passSeconds(UNTIL_A_VISIT - 1);
            assertThat(asked).isEmpty();
            passSeconds(1);
            answer(0);

            // Both offsets go to the lower side, so he looks along both axes.
            verify(spawns).spawn(SANTA, new Location(950, 1_950, -300, 8_191), 7);
            assertThat(WorldLoopExtension.<Long>callInPass(() -> REWARDED_AT.of(player)))
                    .isEqualTo(hoursAgo(Duration.ZERO));
            play.pass(Duration.ofMillis(499));
            shown.verify(() -> Replication.emit(santa, GestureShown.of(santa, 3)), never());
            play.pass(Duration.ofMillis(1));
            shown.verify(() -> Replication.emit(santa, GestureShown.of(santa, 3)));
            play.pass(Duration.ofMillis(9_499));
            verifyNoInteractions(speech);
            play.pass(Duration.ofMillis(1));
            shown.verify(() -> Replication.emit(santa, GestureShown.of(santa, 1)));
            verify(speech).say(santa, NpcStringId.MERRY_CHRISTMAS_THANK_YOU_FOR_RESCUING_ME_FROM_THAT_WRETCHED_TURKEY);
            passSeconds(5);
            verify(speech).say(santa, NpcStringId.I_HAVE_A_GIFT_FOR_S1, "Player");
            passSeconds(4);
            assertThat(bag.content()).isEmpty();
            passSeconds(1);
            shown.verify(() -> Replication.emit(santa, GestureShown.of(santa, 2)));
            verify(speech).say(santa, NpcStringId.TAKE_A_LOOK_AT_THE_INVENTORY_I_HOPE_YOU_LIKE_THE_GIFT_I_GAVE_YOU);
            assertThat(bag.content()).isEqualTo(Map.of(20_101, 1L));
            passSeconds(9);
            verify(spawns, never()).despawn(santa);
            passSeconds(1);
            verify(spawns).despawn(santa);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"level 19", "in a peace zone", "on a flying mount", "not in the game"})
        void santa_shouldNotCome(String why) {
            switch (why) {
                case "level 19" -> when(player.getLevel()).thenReturn(19);
                case "in a peace zone" ->
                    when(player.isInsideZone(ZoneId.PEACE)).thenReturn(true);
                case "on a flying mount" -> when(player.isFlyingMounted()).thenReturn(true);
                default -> when(player.isOnline()).thenReturn(false);
            }

            passSeconds(UNTIL_A_VISIT);

            assertThat(asked).isEmpty();
        }

        @ParameterizedTest(name = "{0} minutes after the last visit: {1}")
        @CsvSource({"719, 0", "720, 1"})
        void santa_shouldComeAgain_afterTwelveHours(int minutes, int visits) {
            passSeconds(UNTIL_A_VISIT);

            answer(hoursAgo(Duration.ofMinutes(minutes)));

            verifySantas(visits);
        }

        @Test
        void santa_shouldComeOnce_toTwoCharactersOfAnAccountInAFight() {
            fighting.add(anotherOfTheAccount());
            passSeconds(UNTIL_A_VISIT);
            assertThat(asked).hasSize(2);

            answer(0);

            verifySantas(1);
        }

        @Test
        void santa_shouldComeOnce_toTwoCharactersOfAnAccountAtDifferentTimes() {
            final Player another = anotherOfTheAccount();
            fight(another);
            when(another.isInsideZone(ZoneId.PEACE)).thenReturn(true);
            answer(0);
            fight(player);
            answer(0);
            verifySantas(1);
            WorldLoopExtension.runInPass(() -> Lives.end(player));

            when(another.isInsideZone(ZoneId.PEACE)).thenReturn(false);
            fight(another);
            answer(0);

            verifySantas(1);
        }

        private Player anotherOfTheAccount() {
            final Player another = comeNear(play.player(), 2, 10);
            final UUID accountId = player.getAccountId();
            when(another.getAccountId()).thenReturn(accountId);
            when(another.getLevel()).thenReturn(80);
            return another;
        }

        /** Nobody else does when Santa looks the next time. */
        private void fight(Player who) {
            fighting.clear();
            fighting.add(who);
            passSeconds(UNTIL_A_VISIT);
        }

        @Test
        void store_shouldBeAskedUntilItAnswers_andSantaComesOnce() {
            passSeconds(UNTIL_A_VISIT);
            assertThat(asked).hasSize(1);
            passSeconds(UNTIL_A_VISIT);
            assertThat(asked).hasSize(2);
            answer(0);
            verifySantas(1);

            passSeconds(3 * UNTIL_A_VISIT);

            assertThat(asked).isEmpty();
            verifySantas(1);
        }

        @Test
        void visit_shouldWaitForItsTurn_whenTheStoreAnswers() {
            passSeconds(UNTIL_A_VISIT);

            try (BusyMassWork work = new BusyMassWork()) {
                answer(0);
                verifySantas(0);
                work.end();
            }

            verifySantas(1);
        }

        @Test
        void gift_shouldNotCome_whenThePlayerLeaves() {
            passSeconds(UNTIL_A_VISIT);
            answer(0);
            WorldLoopExtension.runInPass(() -> Lives.end(player));

            passSeconds(30);

            assertThat(bag.content()).isEmpty();
            verify(spawns).despawn(santa);
        }

        @Test
        void visit_shouldGoOnToItsGift_whenTheEventEnds_andNoOtherBegins() {
            final Player another = comeNear(play.player(), 2, 10);
            when(another.getLevel()).thenReturn(80);
            fighting.add(another);
            passSeconds(UNTIL_A_VISIT);
            final LongConsumer toThePlayer = asked.remove();
            WorldLoopExtension.runInPass(() -> toThePlayer.accept(0));

            WorldLoopExtension.runInPass(() -> Lives.end(event));
            answer(0);
            passSeconds(2 * UNTIL_A_VISIT);

            verifySantas(1);
            assertThat(asked).isEmpty();
            assertThat(bag.content()).isEqualTo(Map.of(20_101, 1L));
        }

        @Test
        void santa_shouldComeNoMore_whenThomasHasComeAgain() {
            fighting.clear();
            passSeconds(4 * 60 * 60);
            verify(spawns, times(2)).spawn(eq(THOMAS), any());

            fighting.add(player);
            passSeconds(2 * UNTIL_A_VISIT);

            assertThat(asked).isEmpty();
        }

        @Test
        void santa_shouldNotCome_whenTheStoreAnswersAfterThomasHasComeAgain() {
            final Player another = comeNear(play.player(), 2, 10);
            when(another.getLevel()).thenReturn(80);
            fighting.add(another);
            passSeconds(UNTIL_A_VISIT);
            assertThat(asked).hasSize(2);
            fighting.clear();
            passSeconds(4 * 60 * 60);
            verify(spawns, times(2)).spawn(eq(THOMAS), any());

            try (BusyMassWork work = new BusyMassWork()) {
                answer(0);
                work.end();
            }

            verifySantas(0);
        }
    }

    @Nested
    class TheBetterGift extends AtThomas {
        @Test
        void firstVisit_shouldBringOneToo() {
            final List<Consumer<Player>> visits = new ArrayList<>();
            final Player another = comeNear(play.player(), 2, 10);
            when(player.getLevel()).thenReturn(80);
            when(another.getLevel()).thenReturn(80);
            when(spawns.spawn(eq(SANTA), any(), anyInt())).thenAnswer(_ -> mock(Npc.class));
            doAnswer(call -> visits.add(call.getArgument(0))).when(fighters).visitPlayers(any());
            doAnswer(call -> {
                        call.<LongConsumer>getArgument(2).accept(0);
                        return null;
                    })
                    .when(accountValues)
                    .findStored(any(), any(), any());
            winThree();
            show(player, 1);
            letHimChoose(3);
            roll = 99;
            letHimAnswer();
            assertThat(bag.content()).isEqualTo(Map.of(20_102, 1L));

            passSeconds(2 * 60);
            WorldLoopExtension.runInPass(() -> visits.getFirst().accept(player));
            passSeconds(1);
            WorldLoopExtension.runInPass(() -> visits.getFirst().accept(another));
            passSeconds(20);

            assertThat(bag.content()).isEqualTo(Map.of(20_102, 2L, 20_101, 1L));
            verify(speech)
                    .say(any(), eq(NpcStringId.TAKE_A_LOOK_AT_THE_INVENTORY_PERHAPS_THERE_MIGHT_BE_A_BIG_PRESENT));
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {THOMAS, SANTA, SLED})
    void click_shouldOpenNothing(int npcId) {
        play.firstTalk(player, play.npc(npcId));

        assertThat(play.pagesOf(player)).isEmpty();
    }

    @Test
    void helper_shouldOpenTheirPage() {
        play.firstTalk(player, play.npc(HELPER));

        assertThat(play.pagesOf(player)).containsExactly("savingsanta.htm");
    }

    /** One by one: a timer that sets the next one counts from the pass it runs in. */
    private void passSeconds(int seconds) {
        for (int i = 0; i < seconds; i++) {
            play.pass(Duration.ofSeconds(1));
        }
    }

    private static SkillHolder skill(int id, int level) {
        return argThat(skill -> (skill != null) && (skill.getSkillId() == id) && (skill.getSkillLevel() == level));
    }
}
