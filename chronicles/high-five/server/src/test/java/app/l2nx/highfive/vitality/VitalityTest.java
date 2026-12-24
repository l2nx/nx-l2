/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.vitality;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.vitality.Nevit.NevitBlessing;
import app.l2nx.highfive.vitality.view.VitalityShown;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
@ResourceLock("RatesConfig")
class VitalityTest {
    private final Player player = WorldTestObjects.player(1);
    private final ClientPort port = mock(ClientPort.class);
    private boolean enabled;
    private float gain;
    private float lost;
    private float recovery;

    @BeforeEach
    void enable() {
        enabled = PlayerConfig.ENABLE_VITALITY;
        gain = RatesConfig.RATE_VITALITY_GAIN;
        lost = RatesConfig.RATE_VITALITY_LOST;
        recovery = RatesConfig.RATE_RECOVERY_VITALITY_PEACE_ZONE;
        PlayerConfig.ENABLE_VITALITY = true;
        RatesConfig.RATE_VITALITY_GAIN = 1;
        RatesConfig.RATE_VITALITY_LOST = 2;
        RatesConfig.RATE_RECOVERY_VITALITY_PEACE_ZONE = 5;
        when(player.getPort()).thenReturn(port);
        when(player.calcStat(eq(Stat.VITALITY_CONSUME_RATE), anyDouble(), any(), any()))
                .thenReturn(1.0);
    }

    @AfterEach
    void restore() {
        PlayerConfig.ENABLE_VITALITY = enabled;
        RatesConfig.RATE_VITALITY_GAIN = gain;
        RatesConfig.RATE_VITALITY_LOST = lost;
        RatesConfig.RATE_RECOVERY_VITALITY_PEACE_ZONE = recovery;
    }

    private void bless() {
        Nevit.NEVIT_BLESSING.attach(player, new NevitBlessing(mock(ScheduledFuture.class)));
    }

    private List<ViewEvent> shown() {
        final ArgumentCaptor<ViewEvent> events = ArgumentCaptor.forClass(ViewEvent.class);
        Mockito.verify(port, Mockito.atLeast(0)).emit(events.capture());
        return events.getAllValues();
    }

    @Nested
    class LevelOf {
        @ParameterizedTest(name = "{0} points -> level {1}")
        @CsvSource({"1, 0", "240, 0", "241, 1", "2000, 1", "2001, 2", "13001, 3", "17000, 3", "17001, 4", "20000, 4"})
        void levelOf_shouldFollowThePoints(int points, int expected) {
            final int actual = WorldLoopExtension.callInPass(() -> {
                Vitality.startWith(player, points);
                return Vitality.levelOf(player);
            });

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void levelOf_shouldBeTheHighest_whileThePlayerIsBlessed() {
            final int actual = WorldLoopExtension.callInPass(() -> {
                Vitality.startWith(player, 1);
                bless();
                return Vitality.levelOf(player);
            });

            assertThat(actual).isEqualTo(Vitality.MAX_LEVEL);
        }
    }

    @Nested
    class ApplyKill {
        @ParameterizedTest(name = "consume rate {0}, blessed {1}: {2} points of the kill leave {3}")
        @CsvSource({
            "1, false, -100, 800",
            "0, false, -100, 1000",
            "-1, false, -100, 1100",
            "1, true, -100, 1100",
            "0, false, 100, 1100"
        })
        void applyKill_shouldFollowTheRateAndTheBlessing(double rate, boolean blessed, float points, int expected) {
            when(player.calcStat(eq(Stat.VITALITY_CONSUME_RATE), anyDouble(), any(), any()))
                    .thenReturn(rate);

            final int actual = WorldLoopExtension.callInPass(() -> {
                Vitality.startWith(player, 1_000);
                if (blessed) {
                    bless();
                }
                Vitality.applyKill(player, points);
                return Vitality.pointsOf(player);
            });

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void applyKill_shouldTellThatTheVitalityIsExhausted_whenTheLastLevelIsLost() {
            WorldLoopExtension.runInPass(() -> {
                Vitality.startWith(player, 300);
                Vitality.applyKill(player, -100);
            });

            assertThat(shown())
                    .containsExactly(
                            MessageShown.of(MessageKey.VITALITY_DECREASED),
                            MessageShown.of(MessageKey.VITALITY_EXHAUSTED));
        }
    }

    @Nested
    class RecoverAway {
        @Test
        void recoverAway_shouldStopAtTheMaximumAndTellNothing() {
            final int actual = WorldLoopExtension.callInPass(() -> {
                Vitality.startWith(player, 16_000);
                Vitality.recoverAway(player, 1_000_000);
                return Vitality.pointsOf(player);
            });

            assertThat(actual).isEqualTo(Vitality.MAX_POINTS);
            assertThat(shown()).isEmpty();
        }
    }

    @Nested
    class Loaded {
        @Test
        void loaded_shouldGiveTheStartingPoints_whenTheCharacterIsNew() {
            final int starting = PlayerConfig.STARTING_VITALITY_POINTS;
            PlayerConfig.STARTING_VITALITY_POINTS = 700;
            try {
                assertThat(pointsAfterLoad(() -> {})).isEqualTo(700);
            } finally {
                PlayerConfig.STARTING_VITALITY_POINTS = starting;
            }
        }

        @Test
        void loaded_shouldKeepTheStoredPoints_whenTheCharacterHasSome() {
            assertThat(pointsAfterLoad(() -> Vitality.startWith(player, 42))).isEqualTo(42);
        }

        private int pointsAfterLoad(Runnable read) {
            return WorldLoopExtension.callInPass(() -> {
                read.run();
                new Vitality().loaded(player, SavedRows.NONE);
                return Vitality.pointsOf(player);
            });
        }
    }

    @Nested
    class Entered {
        private final Vitality vitality = new Vitality();

        @Test
        void entered_shouldRecoverInAPeaceZone_untilThePlayerLeaves() {
            when(player.isInsideZone(ZoneId.PEACE)).thenReturn(true);
            WorldLoopExtension.runInPass(() -> {
                Vitality.startWith(player, 100);
                vitality.entered(player);
            });
            WorldLoopExtension.passAfter(Duration.ofMinutes(1));
            WorldLoopExtension.runInPass(() -> vitality.leaving(player));

            WorldLoopExtension.passAfter(Duration.ofMinutes(5));

            assertThat(shown()).containsExactly(new VitalityShown(105));
        }

        @Test
        void entered_shouldRecoverNothing_whenThePlayerIsOutsideAPeaceZone() {
            WorldLoopExtension.runInPass(() -> {
                Vitality.startWith(player, 100);
                vitality.entered(player);
            });

            WorldLoopExtension.passAfter(Duration.ofMinutes(1));

            assertThat(shown()).isEmpty();
        }
    }
}
