/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00373_SupplierOfReagents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00235_MimirsElixir.Q00235_MimirsElixir;
import java.util.Map;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00373_SupplierOfReagentsTest {
    private static final String NAME = "Q00373_SupplierOfReagents";
    private static final int WESLEY = 30166;
    private static final int URN = 31149;
    private static final int PURE_SILVER = 6320;
    private static final int LUNARGENT = 6029;
    private static final int QUICKSILVER = 6019;
    private static final int WYRM_BLOOD = 6011;
    private static final int BLOOD_ROOT = 6017;
    private static final int DRACOPLASM = 6021;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final QuestProgress elixir = mock(QuestProgress.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00373_SupplierOfReagents(quests, bag));
        doReturn(elixir).when(quests).of(any(), eq(Q00235_MimirsElixir.class));
        player = play.player();
        when(player.getLevel()).thenReturn(57);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest
    @CsvSource({"56, 30166-01.html", "57, 30166-02.htm"})
    void wesley_shouldAskForLevel57(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, WESLEY);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void wesley_shouldGiveTheStoneAndTheManual_andLetThePlayerGoAndComeBack() {
        play.click(player, WESLEY, "30166-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(5904, 1L, 6317, 1L));

        play.click(player, WESLEY, "30166-07.html");
        play.talk(player, WESLEY);

        assertThat(play.pagesOf(player)).containsExactly("30166-04.html", "30166-07.html", "30166-02.htm");
    }

    /** The roll is the last that chooses the item, one more is the next item or none. */
    @ParameterizedTest(name = "{0} with the roll {1}: {3} of {2}")
    @CsvSource({
        "21061, 765, 6015, 3",
        "21061, 875, 6013, 1",
        "21061, 876, 0, 0",
        "20822, 449, 6007, 1",
        "20822, 649, 6018, 1",
        "20822, 650, 0, 0",
        "21115, 615, 6009, 1",
        "21115, 616, 0, 0",
        "21111, 665, 6011, 1",
        "21111, 988, 6012, 1",
        "21111, 989, 0, 0",
        "20813, 617, 6014, 1",
        "20813, 618, 6019, 1",
        "21066, 443, 6010, 1",
        "21066, 444, 0, 0",
        "20828, 657, 6008, 1",
        "20828, 658, 6019, 2"
    })
    void monster_shouldLeaveOneOfItsFinds(int monster, int roll, int item, long count) {
        play.startQuest(player, NAME, 1);

        whenRolling(roll, () -> play.kill(player, monster));

        assertThat(bag.content()).isEqualTo(item == 0 ? Map.of() : Map.of(item, count));
    }

    @ParameterizedTest(name = "{0} and {3} make {5}")
    @CsvSource({
        "03, 6011, 10, 19, 6017, 6021, 30",
        "04, 6012, 10, 20, 6018, 6022, 31",
        "05, 6013, 10, 20, 6018, 6023, 32",
        "06, 6014, 10, 19, 6017, 6024, 33",
        "07, 6015, 10, 19, 6017, 6025, 34",
        "08, 6016, 10, 20, 6018, 6026, 35",
        "09, 6021, 10, 21, 6019, 6027, 36",
        "10, 6022, 10, 22, 6020, 6028, 37",
        "11, 6023, 10, 21, 6019, 6029, 38",
        "12, 6024, 10, 21, 6019, 6030, 39",
        "13, 6025, 10, 22, 6020, 6031, 40",
        "14, 6026, 10, 22, 6020, 6032, 41",
        "15, 6028, 1, 23, 6031, 6033, 42",
        "16, 6029, 1, 24, 6030, 6034, 43"
    })
    void formula_shouldMakeItsReagent_once(
            String ingredientPage,
            int ingredient,
            int count,
            String catalystPage,
            int catalyst,
            int reagent,
            String page) {
        play.startQuest(player, NAME, 1);
        bag.with(ingredient, count).with(catalyst, 1);

        pages("02", ingredientPage, "18", catalystPage, "26", "27");
        play.click(player, URN, "mixitems");
        play.click(player, URN, "mixitems");

        assertThat(bag.content()).isEqualTo(Map.of(reagent, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        page("02"),
                        page(ingredientPage),
                        page("18"),
                        page(catalystPage),
                        page("26"),
                        page("27"),
                        page(page),
                        page("44"));
    }

    @ParameterizedTest(name = "{0} with the roll {1}")
    @CsvSource({"28a, 32, 3", "28a, 33, 0", "29a, 19, 5", "29a, 20, 0", "27, 99, 1"})
    void heat_shouldDecideWhatComesOut(String temperature, int roll, long made) {
        play.startQuest(player, NAME, 1);
        bag.with(WYRM_BLOOD, 11).with(BLOOD_ROOT, 2);
        pages("02", "03", "19", "26");

        whenRolling(roll, () -> pages(temperature));
        play.click(player, URN, "mixitems");

        assertThat(bag.content())
                .isEqualTo(
                        made == 0
                                ? Map.of(WYRM_BLOOD, 1L, BLOOD_ROOT, 1L)
                                : Map.of(WYRM_BLOOD, 1L, BLOOD_ROOT, 1L, DRACOPLASM, made));
        assertThat(play.pagesOf(player)).endsWith(page(made == 0 ? "45" : "30"));
    }

    @Test
    void missingIngredient_shouldCostNothing_butAMissingCatalystWhatIsInTheUrn() {
        play.startQuest(player, NAME, 1);
        bag.with(WYRM_BLOOD, 9);
        pages("03", "19");
        assertThat(bag.content()).isEqualTo(Map.of(WYRM_BLOOD, 9L));

        bag.with(WYRM_BLOOD, 2);
        pages("03", "20");

        assertThat(bag.content()).isEqualTo(Map.of(WYRM_BLOOD, 1L));
        assertThat(play.pagesOf(player)).containsExactly(page("17"), page("17"), page("03"), page("25"));
    }

    @Test
    void wrongMixture_shouldBeLost() {
        play.startQuest(player, NAME, 1);
        bag.with(WYRM_BLOOD, 10).with(QUICKSILVER, 1);

        pages("03", "21", "27");
        play.click(player, URN, "mixitems");

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player)).endsWith(page("44"));
    }

    @Test
    void ingredients_shouldBeThere_whenTheUrnMixesThem() {
        play.startQuest(player, NAME, 1);
        bag.with(WYRM_BLOOD, 10).with(BLOOD_ROOT, 1);
        pages("03", "19", "27");
        bag.with(WYRM_BLOOD, -1);

        play.click(player, URN, "mixitems");

        assertThat(bag.content()).isEqualTo(Map.of(WYRM_BLOOD, 9L, BLOOD_ROOT, 1L));
        assertThat(play.pagesOf(player)).endsWith(page("44"));
    }

    @ParameterizedTest(name = "Mimir's Elixir under way: {0}, silver held: {1}")
    @CsvSource({"true, 0, 1", "false, 0, 0", "true, 1, 1"})
    void pureSilver_shouldBeMadeOnce_forMimirsElixir(boolean underWay, long held, long silver) {
        play.startQuest(player, NAME, 1);
        when(elixir.isStarted()).thenReturn(underWay);
        bag.with(LUNARGENT, 1).with(QUICKSILVER, 1);
        if (held > 0) {
            bag.with(PURE_SILVER, held);
        }

        pages("16", "21", "26");
        whenRolling(0, () -> pages("29a"));
        play.click(player, URN, "mixitems");

        final boolean made = silver > held;
        assertThat(bag.count(player, PURE_SILVER)).isEqualTo(silver);
        assertThat(bag.count(player, LUNARGENT)).isEqualTo(made ? 0 : 1);
        assertThat(play.pagesOf(player)).contains(page("26a")).endsWith(page(made ? "46" : "44"));
    }

    private void pages(String... numbers) {
        for (String number : numbers) {
            play.click(player, URN, page(number));
        }
    }

    private static String page(String number) {
        return "31149-" + number + ".html";
    }

    /** Every draw answers with this number. */
    private void whenRolling(int roll, Runnable action) {
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(anyInt())).thenReturn(roll);
        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            action.run();
        }
    }
}
