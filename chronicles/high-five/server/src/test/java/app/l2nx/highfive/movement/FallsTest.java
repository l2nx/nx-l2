/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class FallsTest {
    private static final Duration UNTIL_IT_LANDS = Duration.ofMillis(1_500);

    private final Player player = mock(Player.class);
    private double hp;

    @BeforeEach
    void setUp() {
        final PlayerTemplate template = mock(PlayerTemplate.class);
        when(player.getBaseTemplate()).thenReturn(template);
        when(player.getZ()).thenReturn(4_000);
        when(player.getCurrentHp()).thenAnswer(_ -> hp);
        doAnswer(call -> {
                    if (!player.isDead()) {
                        hp -= call.<Double>getArgument(0);
                    }
                    return null;
                })
                .when(player)
                .reduceCurrentHp(anyDouble(), any(), anyBoolean(), anyBoolean(), any());
    }

    private void falls(double damage) {
        when(player.calcStat(eq(Stat.FALL), anyDouble(), any(), any())).thenReturn(damage);
        try (MockedStatic<Geo> geo = mockStatic(Geo.class)) {
            geo.when(() -> Geo.covers(anyInt(), anyInt())).thenReturn(true);
            WorldLoopExtension.runInPass(() -> Falls.isFalling(player, 0));
        }
    }

    @ParameterizedTest(name = "damage of {0} with {1} HP: {2}")
    @CsvSource({"4500, 100, 99", "50, 1000, 50"})
    void land_shouldNameTheHpThatWasLost(double damage, double before, int lost) {
        hp = before;
        falls(damage);

        WorldLoopExtension.passAfter(UNTIL_IT_LANDS);

        verify(player)
                .tell(MessageShown.builder(MessageKey.YOU_RECEIVED_S1_FALLING_DAMAGE)
                        .number(lost)
                        .build());
    }

    @Test
    void land_shouldSayNothing_whenThePlayerHasDiedOnTheWay() {
        hp = 100;
        falls(50);
        hp = 0;
        when(player.isDead()).thenReturn(true);

        WorldLoopExtension.passAfter(UNTIL_IT_LANDS);

        verify(player, never()).tell(any(MessageShown.class));
    }
}
