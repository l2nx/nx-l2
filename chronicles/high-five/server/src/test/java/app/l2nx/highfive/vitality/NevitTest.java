/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.variables.PlayerVariables;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.vitality.view.NevitBlessingShown;
import app.l2nx.highfive.vitality.view.NevitHuntShown;
import app.l2nx.highfive.vitality.view.NevitPointsShown;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;

@ExtendWith(ClockBridgeExtension.class)
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
class NevitTest {
    private final Player player = WorldTestObjects.player(1);
    private final ClientPort port = mock(ClientPort.class);
    private final PlayerVariables variables =
            WorldLoopExtension.callInPass(() -> new PlayerVariables(new UUID(0, 1), Map.of()));
    private final Nevit nevit = new Nevit();

    private final boolean enabled = PlayerConfig.NEVIT_ENABLED;
    private final int maxPoints = PlayerConfig.NEVIT_MAX_POINTS;
    private final int blessingTime = PlayerConfig.NEVIT_BONUS_EFFECT_TIME;
    private final int huntingTime = PlayerConfig.NEVIT_ADVENT_TIME;
    private final boolean huntingTimeIgnored = PlayerConfig.NEVIT_IGNORE_ADVENT_TIME;

    @BeforeEach
    void setUp() {
        PlayerConfig.NEVIT_ENABLED = true;
        PlayerConfig.NEVIT_MAX_POINTS = 7_200;
        PlayerConfig.NEVIT_BONUS_EFFECT_TIME = 180;
        PlayerConfig.NEVIT_ADVENT_TIME = 14_400;
        PlayerConfig.NEVIT_IGNORE_ADVENT_TIME = false;
        when(player.getPort()).thenReturn(port);
        when(player.getVariables()).thenReturn(variables);
        when(player.getLastAccess()).thenReturn(ClockBridgeExtension.WALL_START.toEpochMilli());
    }

    @AfterEach
    void restore() {
        PlayerConfig.NEVIT_ENABLED = enabled;
        PlayerConfig.NEVIT_MAX_POINTS = maxPoints;
        PlayerConfig.NEVIT_BONUS_EFFECT_TIME = blessingTime;
        PlayerConfig.NEVIT_ADVENT_TIME = huntingTime;
        PlayerConfig.NEVIT_IGNORE_ADVENT_TIME = huntingTimeIgnored;
    }

    private void store(String name, int value) {
        WorldLoopExtension.runInPass(() -> variables.set(name, value));
    }

    private int stored(String name) {
        return WorldLoopExtension.callInPass(() -> variables.getInt(name, 0));
    }

    private boolean isBlessed() {
        return WorldLoopExtension.callInPass(() -> Nevit.isBlessed(player));
    }

    private List<ViewEvent> shown() {
        final ArgumentCaptor<ViewEvent> events = ArgumentCaptor.forClass(ViewEvent.class);
        verify(port, atLeast(0)).emit(events.capture());
        return events.getAllValues();
    }

    @Nested
    class AddPoints {
        @Test
        void addPoints_shouldTellAndShowThem_whenTheyReachHalf() {
            store("hunting_points", 3_528);

            WorldLoopExtension.runInPass(() -> Nevit.addPoints(player, 72));

            assertThat(shown())
                    .containsExactly(MessageShown.of(MessageKey.NEVIT_BLESSING_GROWS), new NevitPointsShown(3_600));
        }

        @Test
        void addPoints_shouldBlessForATime_onceThereAreEnough() {
            store("hunting_points", 7_200);

            WorldLoopExtension.runInPass(() -> Nevit.addPoints(player, 72));
            assertThat(isBlessed()).isTrue();
            assertThat(stored("hunting_points")).isZero();
            assertThat(stored("nevit_b")).isEqualTo(180);
            WorldLoopExtension.passAfter(Duration.ofSeconds(180));

            assertThat(isBlessed()).isFalse();
            assertThat(stored("nevit_b")).isZero();
            assertThat(shown())
                    .containsExactly(
                            new NevitBlessingShown(180),
                            MessageShown.of(MessageKey.NEVIT_BLESSED),
                            new NevitPointsShown(0),
                            new NevitBlessingShown(0),
                            new NevitPointsShown(0),
                            MessageShown.of(MessageKey.NEVIT_BLESSING_ENDED));
        }

        @Test
        void addPoints_shouldEarnNothing_whileThePlayerIsBlessed() {
            store("nevit_b", 60);

            WorldLoopExtension.runInPass(() -> {
                nevit.entered(player);
                Nevit.addPoints(player, 2_000);
            });

            assertThat(stored("hunting_points")).isZero();
        }
    }

    @Nested
    class Hunt {
        @Test
        void hunt_shouldEarnPointsForHalfAMinute_untilTheNextExperience() {
            WorldLoopExtension.runInPass(() -> {
                Nevit.hunt(player);
                Nevit.hunt(player);
            });

            WorldLoopExtension.passAfter(Duration.ofSeconds(30));
            WorldLoopExtension.passAfter(Duration.ofMinutes(5));

            assertThat(stored("hunting_time")).isEqualTo(30);
            assertThat(stored("hunting_points")).isEqualTo(72);
        }

        @Test
        void hunt_shouldEndWithTheHuntingTimeOfTheDay() {
            store("hunting_time", 14_370);
            WorldLoopExtension.runInPass(() -> Nevit.hunt(player));
            WorldLoopExtension.passAfter(Duration.ofSeconds(30));

            WorldLoopExtension.runInPass(() -> Nevit.hunt(player));

            assertThat(shown()).containsExactly(new NevitHuntShown(14_370, false), new NevitHuntShown(14_400, true));
        }
    }

    @Nested
    class StopHunt {
        @Test
        void stopHunt_shouldEarnNothing_forAnUnfinishedHalfMinute() {
            WorldLoopExtension.runInPass(() -> {
                Nevit.hunt(player);
                Nevit.stopHunt(player);
            });

            WorldLoopExtension.passAfter(Duration.ofMinutes(1));

            assertThat(stored("hunting_time")).isZero();
            assertThat(stored("hunting_points")).isZero();
        }
    }

    @Nested
    class Entered {
        @Test
        void entered_shouldStartTheHuntingTimeAgain_whenThePlayerWasAwayAtTheReset() {
            store("hunting_time", 900);
            when(player.getLastAccess())
                    .thenReturn(ClockBridgeExtension.WALL_START
                            .minus(Duration.ofDays(1))
                            .toEpochMilli());

            WorldLoopExtension.runInPass(() -> nevit.entered(player));

            assertThat(stored("hunting_time")).isZero();
        }

        @Test
        void entered_shouldStartNothing_whenThePlayerIsRestoredOffline() {
            store("nevit_b", 60);
            when(player.isInOfflineMode()).thenReturn(true);

            WorldLoopExtension.runInPass(() -> nevit.entered(player));

            assertThat(isBlessed()).isFalse();
            assertThat(shown()).isEmpty();
        }
    }

    @Nested
    class Leaving {
        @Test
        void leaving_shouldKeepWhatIsLeftOfTheBlessing() {
            store("nevit_b", 60);
            WorldLoopExtension.runInPass(() -> nevit.entered(player));
            WorldLoopExtension.passAfter(Duration.ofSeconds(20));

            WorldLoopExtension.runInPass(() -> nevit.leaving(player));
            WorldLoopExtension.passAfter(Duration.ofMinutes(5));

            assertThat(stored("nevit_b")).isEqualTo(40);
            assertThat(isBlessed()).isFalse();
        }
    }
}
