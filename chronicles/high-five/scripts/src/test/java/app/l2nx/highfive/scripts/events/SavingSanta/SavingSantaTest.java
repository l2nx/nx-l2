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
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Messages;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.events.RunningEvent;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.function.Consumer;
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
    private static final NpcStringId FIRST_BOAST = NpcStringId.IT_S_HURTING_I_M_IN_PAIN_WHAT_CAN_I_DO_FOR_THE_PAIN;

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
                RunningEvent.since(Instant.EPOCH, event),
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

        /** The longest a test waits is five hours. */
        private void passSeconds(int seconds) {
            for (int i = 0; i < seconds; i++) {
                play.pass(Duration.ofSeconds(1));
            }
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
            passSeconds(1);
            verify(spawns).despawn(thomas);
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
            verifyNoInteractions(casting, speech, messages);
            verify(spawns, never()).despawn(thomas);
            passSeconds(1);
            verify(spawns).despawn(thomas);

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

    private static SkillHolder skill(int id, int level) {
        return argThat(skill -> (skill != null) && (skill.getSkillId() == id) && (skill.getSkillLevel() == level));
    }
}
