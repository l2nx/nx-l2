/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.seeddefence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.gracia.GraciaSeedsFixture;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00697_DefendTheHallOfErosion.Q00697_DefendTheHallOfErosion;
import app.l2nx.highfive.scripts.quests.Q00698_BlockTheLordsEscape.Q00698_BlockTheLordsEscape;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ParameterizedClass(name = "{0}")
@MethodSource("defences")
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class SeedDefenceCourseTest {
    private static final int TEPIOS = 32603;
    private static final int STONE = 14052;

    @Parameter(0)
    private String name;

    @Parameter(1)
    private Function<SeedDefenceCourse, Script> script;

    @Parameter(2)
    private int stage;

    @Parameter(3)
    private int fewest;

    @Parameter(4)
    private int most;

    @Parameter(5)
    private boolean atRewardRate;

    private final Bag bag = spy(new Bag());
    private final Quests quests = new Quests();
    private ScriptPlay play;
    private Player player;

    static Stream<Arguments> defences() {
        final Function<SeedDefenceCourse, Script> erosion = Q00697_DefendTheHallOfErosion::new;
        final Function<SeedDefenceCourse, Script> heart = Q00698_BlockTheLordsEscape::new;
        return Stream.of(
                arguments("Q00697_DefendTheHallOfErosion", erosion, 4, 12, 20, false),
                arguments("Q00698_BlockTheLordsEscape", heart, 5, 5, 8, true));
    }

    @BeforeEach
    void setUp() {
        doAnswer(call -> bag.with(call.getArgument(1), call.getArgument(2)))
                .when(bag)
                .reward(any(), anyInt(), anyLong());
        GraciaSeedsFixture.infinityIsAt(stage);
        play = new ScriptPlay(script.apply(new SeedDefenceCourse(quests, bag, new SeedOfInfinity())));
        player = play.player();
        when(player.getLevel()).thenReturn(75);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"74, 32603-00.html", "75, 32603-01.htm"})
    void tepios_shouldAskForDefenders_fromLevel75(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, TEPIOS);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "stage {0}")
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void tepios_shouldAskForDefenders_onlyAtTheStageOfTheDefence(int now) {
        GraciaSeedsFixture.infinityIsAt(now);

        play.talk(player, TEPIOS);
        play.click(player, TEPIOS, "32603-03.html");

        assertThat(play.pagesOf(player))
                .isEqualTo(
                        now == stage
                                ? List.of("32603-01.htm", "32603-03.html")
                                : List.of("32603-00a.html", "32603-00a.html"));
    }

    @Test
    void tepios_shouldPayNothing_beforeTheDefenceHasHeld() {
        play.click(player, TEPIOS, "32603-02.html");
        play.click(player, TEPIOS, "32603-03.html");
        play.talk(player, TEPIOS);

        assertThat(play.pagesOf(player)).containsExactly("32603-02.html", "32603-03.html", "32603-04.html");
        assertThat(bag.content()).isEmpty();
    }

    @ParameterizedTest(name = "the most: {0}")
    @ValueSource(booleans = {false, true})
    void defence_shouldBePaidOnce_alsoAtALaterStage(boolean lucky) {
        play.startQuest(player, name, 1);
        // As the script of the hall writes it.
        WorldLoopExtension.runInPass(() -> quests.byName(player, name).set(QuestCounter.named("defenceDone"), 1));
        GraciaSeedsFixture.infinityIsAt(1);

        drawing(lucky, () -> {
            play.talk(player, TEPIOS);
            play.talk(player, TEPIOS);
        });

        final long stones = lucky ? most : fewest;
        assertThat(bag.content()).isEqualTo(Map.of(STONE, stones));
        verify(bag, times(atRewardRate ? 1 : 0)).reward(player, STONE, stones);
        assertThat(play.pagesOf(player)).containsExactly("32603-05.html", "32603-00a.html");
    }

    @Test
    void defence_shouldBeOpenAgain_afterItWasPaid() {
        play.startQuest(player, name, 1);
        WorldLoopExtension.runInPass(() -> quests.byName(player, name).set(QuestCounter.named("defenceDone"), 1));
        drawing(false, () -> play.talk(player, TEPIOS));

        play.click(player, TEPIOS, "32603-03.html");
        play.talk(player, TEPIOS);

        assertThat(play.pagesOf(player)).containsExactly("32603-05.html", "32603-03.html", "32603-04.html");
    }

    /** Chance draws the least or the most of what it may. */
    private static void drawing(boolean most, Runnable action) {
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(anyInt(), anyInt()))
                .thenAnswer(call -> most ? call.<Integer>getArgument(1) - 1 : call.<Integer>getArgument(0));
        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            action.run();
        }
    }
}
