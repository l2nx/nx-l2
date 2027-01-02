/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.fishing;

import static app.l2nx.highfive.mechanics.fishing.FishGroup.FISH_BOX;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.HS_FISH;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.SWIFT;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.UGLY;
import static app.l2nx.highfive.mechanics.fishing.FishGroup.WIDE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.xml.FishData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.fishing.view.LineCast;
import app.l2nx.highfive.fishing.view.LineReeledIn;
import app.l2nx.highfive.mechanics.fishing.Fish;
import app.l2nx.highfive.mechanics.fishing.FishGroup;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.GameTimeTaskManager;
import app.l2nx.highfive.world.combat.CreatureDied;
import app.l2nx.highfive.world.movement.TeleportStarted;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(ClockBridgeExtension.class)
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class AnglingTest {
    // A cast of a player with Fishing Expertise 27 is for a fish of level 26 or 27, without it for one of level 1.
    private static final int MASTER = 27;
    private static final int NOVICE = 0;
    private static final Location BAIT = new Location(10, 20, 30);

    private final Player player = WorldTestObjects.player(1);
    private final ClientPort port = mock(ClientPort.class);
    private final Angling angling = new Angling();

    @BeforeEach
    void setUp() {
        when(player.getPort()).thenReturn(port);
        doCallRealMethod().when(port).emitShared(any());
        when(player.getEffectList()).thenReturn(mock(EffectList.class));
    }

    private static Item lure(boolean nightLure, Map<FishGroup, Integer> fishGroups) {
        final EtcItem template = mock(EtcItem.class);
        when(template.isNightLure()).thenReturn(nightLure);
        when(template.getFishGroups()).thenReturn(fishGroups);
        when(template.getBiteCheckPercent()).thenReturn(100);
        final Item lure = mock(Item.class);
        when(lure.getEtcItem()).thenReturn(template);
        return lure;
    }

    private FishGroup cast(Item lure, int expertise, boolean hotSprings, boolean night) {
        when(player.getSkillLevel(1315)).thenReturn(expertise);
        final GameTimeTaskManager time = mock(GameTimeTaskManager.class);
        when(time.isNight()).thenReturn(night);
        try (MockedStatic<GameTimeTaskManager> bridge = mockStatic(GameTimeTaskManager.class)) {
            bridge.when(GameTimeTaskManager::getInstance).thenReturn(time);
            WorldLoopExtension.runInPass(() -> Angling.cast(player, lure, BAIT, hotSprings));
        }
        return shown().stream()
                .filter(LineCast.class::isInstance)
                .map(LineCast.class::cast)
                .findFirst()
                .orElseThrow()
                .fishGroup();
    }

    private List<ViewEvent> shown() {
        final ArgumentCaptor<ViewEvent> events = ArgumentCaptor.forClass(ViewEvent.class);
        verify(port, atLeast(0)).emit(events.capture());
        return events.getAllValues();
    }

    private boolean isFishing() {
        return WorldLoopExtension.callInPass(() -> Angling.isFishing(player));
    }

    @Nested
    class Cast {
        @ParameterizedTest(name = "roll {0} -> {1}")
        @CsvSource({
            "0, SWIFT",
            "54, SWIFT",
            "55, UGLY",
            "74, UGLY",
            "75, WIDE",
            "94, WIDE",
            "95, FISH_BOX",
            "99, FISH_BOX"
        })
        void cast_shouldPickTheGroupByWeight(int roll, FishGroup expected) {
            final Item lure = lure(false, Map.of(SWIFT, 55, WIDE, 20, UGLY, 20, FISH_BOX, 5));
            final RandomGenerator random = mock(RandomGenerator.class);
            when(random.nextInt(100)).thenReturn(roll);

            final FishGroup actual;
            try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class)) {
                clock.when(ClockBridge::random).thenReturn(random);
                actual = cast(lure, NOVICE, false, false);
            }

            assertThat(actual).isEqualTo(expected);
        }

        @ParameterizedTest(name = "expertise {0}, Hot Springs {1} -> {2}")
        @CsvSource({"27, true, HS_FISH", "27, false, NONE", "0, true, NONE"})
        void cast_shouldCatchTheHotSpringsFishOnlyInTheHotSpringsAtItsLevel(
                int expertise, boolean hotSprings, FishGroup expected) {
            final FishGroup actual = cast(lure(false, Map.of(HS_FISH, 100)), expertise, hotSprings, false);

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void cast_shouldCatchTheHotSpringsFish_whenTheRollFallsBelowItsFirstLevel() {
            final RandomGenerator random = mock(RandomGenerator.class);
            // 60 of 100 is one level below the angler's.
            when(random.nextInt(100)).thenReturn(60);

            final FishGroup actual;
            try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class)) {
                clock.when(ClockBridge::random).thenReturn(random);
                actual = cast(lure(false, Map.of(HS_FISH, 100)), 20, true, false);
            }

            assertThat(actual).isEqualTo(HS_FISH);
        }

        /** Half of the fish have the level of the angler, 35 percent are one level below, 15 one above. */
        @ParameterizedTest(name = "a roll of {0}: level {1}")
        @CsvSource({"49, 10", "50, 9", "84, 9", "85, 11"})
        void cast_shouldPickTheLevelByItsChance(int roll, int level) {
            final Fish fish = mock(Fish.class);
            when(fish.getFishGroup()).thenReturn(SWIFT);
            when(fish.getBiteCheckTenths()).thenReturn(5);
            final FishData data = mock(FishData.class);
            when(data.getFish(anyInt())).thenReturn(List.of(fish));
            final RandomGenerator random = mock(RandomGenerator.class);
            when(random.nextInt(100)).thenReturn(roll);

            try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class);
                    MockedStatic<FishData> bridge = mockStatic(FishData.class)) {
                clock.when(ClockBridge::random).thenReturn(random);
                bridge.when(FishData::getInstance).thenReturn(data);
                cast(lure(false, Map.of(SWIFT, 1)), 10, false, false);
            }

            verify(data, atLeastOnce()).getFish(level);
        }

        @Test
        void cast_shouldCatchAnotherGroupOfTheLure_whenTheHotSpringsFishIsOutOfReach() {
            final FishGroup actual = cast(lure(false, Map.of(HS_FISH, 100_000, SWIFT, 1)), MASTER, false, false);

            assertThat(actual).isEqualTo(SWIFT);
        }

        @ParameterizedTest(name = "night lure {0}, night {1} -> {2}")
        @CsvSource({"true, true, SWIFT", "true, false, NONE", "false, true, NONE", "false, false, SWIFT"})
        void cast_shouldBiteOnlyAtTheTimeOfTheLure(boolean nightLure, boolean night, FishGroup expected) {
            final FishGroup actual = cast(lure(nightLure, Map.of(SWIFT, 1)), NOVICE, false, night);

            assertThat(actual).isEqualTo(expected);
        }

        @ParameterizedTest(name = "{0} percent")
        @CsvSource({"133, 665", "100, 500", "66, 330"})
        void cast_shouldCheckForABiteAsOftenAsTheLureSays(int percent, long expected) {
            final Fish fish = mock(Fish.class);
            when(fish.getBiteCheckTenths()).thenReturn(5);
            when(fish.getFishGroup()).thenReturn(SWIFT);
            when(fish.getMaxWaitSeconds()).thenReturn(60);
            final Item lure = lure(false, Map.of(SWIFT, 1));
            when(lure.getEtcItem().getBiteCheckPercent()).thenReturn(percent);
            final FishData data = mock(FishData.class);
            when(data.getFish(anyInt())).thenReturn(List.of(fish));
            try (MockedStatic<FishData> bridge = mockStatic(FishData.class)) {
                bridge.when(FishData::getInstance).thenReturn(data);
                cast(lure, NOVICE, false, false);
            }

            // The first check runs after 10 s; from then on the delay to the next one is the period.
            WorldLoopExtension.passAfter(Duration.ofSeconds(10));

            final long actual = WorldLoopExtension.callInPass(
                    () -> Angling.CAST_LINE.get(player).getBiteCheck().getDelay(TimeUnit.MILLISECONDS));
            assertThat(actual).isEqualTo(expected);
        }
    }

    @Nested
    class GiveUp {
        @Test
        void giveUp_shouldReelTheLineInWithoutTheBait_whenNoFishHasBitten() {
            cast(lure(false, Map.of(SWIFT, 1)), NOVICE, false, false);

            WorldLoopExtension.runInPass(() -> Angling.giveUp(player));

            assertThat(isFishing()).isFalse();
            assertThat(shown())
                    .endsWith(
                            MessageShown.of(MessageKey.FISHING_BAIT_LOST),
                            new LineReeledIn(player.getObjectId(), false),
                            MessageShown.of(MessageKey.FISHING_LINE_REELED_IN));
            verify(player).setImmobilized(false);
        }
    }

    @Nested
    class On {
        @Test
        void on_shouldReelTheLineIn_whenThePlayerDies() {
            cast(lure(false, Map.of(SWIFT, 1)), NOVICE, false, false);

            WorldLoopExtension.runInPass(() -> angling.on(new CreatureDied(player, null)));

            assertThat(isFishing()).isFalse();
            assertThat(shown()).contains(new LineReeledIn(player.getObjectId(), false));
            verify(player).setImmobilized(false);
        }

        @Test
        void on_shouldReelTheLineIn_whenThePlayerIsTeleported() {
            cast(lure(false, Map.of(SWIFT, 1)), NOVICE, false, false);

            WorldLoopExtension.runInPass(() -> angling.on(new TeleportStarted(player)));

            assertThat(isFishing()).isFalse();
            assertThat(shown()).contains(new LineReeledIn(player.getObjectId(), false));
        }

        @Test
        void on_shouldDoNothing_whenThePlayerIsNotFishing() {
            WorldLoopExtension.runInPass(() -> {
                angling.on(new CreatureDied(player, null));
                angling.on(new TeleportStarted(player));
            });

            assertThat(shown()).isEmpty();
            verify(player, never()).setImmobilized(false);
        }
    }

    @Nested
    class Leaving {
        @Test
        void leaving_shouldEndTheWaitForABite() {
            cast(lure(false, Map.of(SWIFT, 1)), NOVICE, false, false);
            WorldLoopExtension.runInPass(() -> angling.leaving(player));
            final int before = shown().size();

            WorldLoopExtension.passAfter(Duration.ofMinutes(5));

            assertThat(isFishing()).isFalse();
            assertThat(shown()).hasSize(before);
        }
    }
}
