/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.vitality;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.character.PlayTimes;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.vitality.model.NevitProgress;
import app.l2nx.highfive.vitality.repository.CharacterNevitProgressRepository;
import app.l2nx.highfive.vitality.repository.NevitProgressTable;
import app.l2nx.highfive.vitality.view.NevitBlessingShown;
import app.l2nx.highfive.vitality.view.NevitHuntShown;
import app.l2nx.highfive.vitality.view.NevitPointsShown;
import java.time.Duration;
import java.util.List;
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
    private final Nevit nevit = new Nevit(new NevitProgressTable(mock(CharacterNevitProgressRepository.class)));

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
        WorldLoopExtension.runInPass(() -> {
            PlayTimes.startWith(player, 0, ClockBridgeExtension.WALL_START);
            nevit.loaded(player, SavedRows.NONE);
        });
    }

    @AfterEach
    void restore() {
        PlayerConfig.NEVIT_ENABLED = enabled;
        PlayerConfig.NEVIT_MAX_POINTS = maxPoints;
        PlayerConfig.NEVIT_BONUS_EFFECT_TIME = blessingTime;
        PlayerConfig.NEVIT_ADVENT_TIME = huntingTime;
        PlayerConfig.NEVIT_IGNORE_ADVENT_TIME = huntingTimeIgnored;
    }

    private void hold(NevitProgress progress) {
        WorldLoopExtension.runInPass(() -> NevitProgress.KEY.attach(player, progress));
    }

    private NevitProgress held() {
        return WorldLoopExtension.callInPass(() -> NevitProgress.KEY.require(player));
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
            hold(NevitProgress.NONE.toBuilder().points(3_528).build());

            WorldLoopExtension.runInPass(() -> Nevit.addPoints(player, 72));

            assertThat(shown())
                    .containsExactly(MessageShown.of(MessageKey.NEVIT_BLESSING_GROWS), new NevitPointsShown(3_600));
        }

        @Test
        void addPoints_shouldBlessForATime_onceThereAreEnough() {
            hold(NevitProgress.NONE.toBuilder().points(7_200).build());

            WorldLoopExtension.runInPass(() -> Nevit.addPoints(player, 72));
            assertThat(isBlessed()).isTrue();
            assertThat(held().points()).isZero();
            assertThat(held().blessingSeconds()).isEqualTo(180);
            WorldLoopExtension.passAfter(Duration.ofSeconds(180));

            assertThat(isBlessed()).isFalse();
            assertThat(held().blessingSeconds()).isZero();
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
            hold(NevitProgress.NONE.toBuilder().blessingSeconds(60).build());

            WorldLoopExtension.runInPass(() -> {
                nevit.entered(player);
                Nevit.addPoints(player, 2_000);
            });

            assertThat(held().points()).isZero();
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

            assertThat(held().huntingSeconds()).isEqualTo(30);
            assertThat(held().points()).isEqualTo(72);
        }

        @Test
        void hunt_shouldEndWithTheHuntingTimeOfTheDay() {
            hold(NevitProgress.NONE.toBuilder().huntingSeconds(14_370).build());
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

            assertThat(held().huntingSeconds()).isZero();
            assertThat(held().points()).isZero();
        }
    }

    @Nested
    class Entered {
        @Test
        void entered_shouldStartTheHuntingTimeAgain_whenThePlayerWasAwayAtTheReset() {
            hold(NevitProgress.NONE.toBuilder().huntingSeconds(900).build());
            WorldLoopExtension.runInPass(() -> {
                PlayTimes.startWith(player, 0, ClockBridgeExtension.WALL_START.minus(Duration.ofDays(1)));
                nevit.entered(player);
            });

            assertThat(held().huntingSeconds()).isZero();
        }

        @Test
        void entered_shouldStartNothing_whenThePlayerIsRestoredOffline() {
            hold(NevitProgress.NONE.toBuilder().blessingSeconds(60).build());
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
            hold(NevitProgress.NONE.toBuilder().blessingSeconds(60).build());
            WorldLoopExtension.runInPass(() -> nevit.entered(player));
            WorldLoopExtension.passAfter(Duration.ofSeconds(20));

            WorldLoopExtension.runInPass(() -> nevit.leaving(player));
            WorldLoopExtension.passAfter(Duration.ofMinutes(5));

            assertThat(held().blessingSeconds()).isEqualTo(40);
            assertThat(isBlessed()).isFalse();
        }
    }
}
