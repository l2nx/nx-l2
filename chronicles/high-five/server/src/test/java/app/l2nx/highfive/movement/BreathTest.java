/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class BreathTest {
    private final Player player = mock(Player.class);

    @ParameterizedTest(name = "teleporting {0}: {1} times")
    @CsvSource({"false, 1", "true, 0"})
    void breath_shouldDrownNobody_whoIsBetweenTwoPlaces(boolean teleporting, int hurt) {
        when(player.isTeleporting()).thenReturn(teleporting);
        when(player.getMaxHp()).thenReturn(5_000);
        WorldLoopExtension.runInPass(() -> Perils.holdBreath(player));

        WorldLoopExtension.passAfter(Duration.ofSeconds(60));

        verify(player, times(hurt)).reduceCurrentHp(eq(50d), any(), anyBoolean(), anyBoolean(), any());
    }

    @Test
    void breath_shouldNameTheHpThatWasLost() {
        when(player.getMaxHp()).thenReturn(5_000);
        when(player.getCurrentHp()).thenReturn(1_000d, 950d);
        WorldLoopExtension.runInPass(() -> Perils.holdBreath(player));

        WorldLoopExtension.passAfter(Duration.ofSeconds(60));

        verify(player)
                .tell(MessageShown.builder(MessageKey.YOU_HAVE_TAKEN_S1_DAMAGE_BECAUSE_YOU_WERE_UNABLE_TO_BREATHE)
                        .number(50)
                        .build());
    }

    @Test
    void breath_shouldSayNothing_whenNoHpWasLost() {
        when(player.getMaxHp()).thenReturn(5_000);
        when(player.getCurrentHp()).thenReturn(1_000d);
        WorldLoopExtension.runInPass(() -> Perils.holdBreath(player));

        WorldLoopExtension.passAfter(Duration.ofSeconds(60));

        verify(player, never()).tell(any(MessageShown.class));
    }

    @Test
    void follow_shouldRelease_outOfTheWater() {
        WorldLoopExtension.runInPass(() -> Perils.holdBreath(player));
        when(player.isInsideZone(ZoneId.WATER)).thenReturn(false);

        final boolean held = WorldLoopExtension.callInPass(() -> {
            Breath.follow(player);
            return Breath.isHeld(player);
        });

        assertThat(held).isFalse();
    }
}
