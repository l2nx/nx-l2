/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.combat.view.Revived;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.movement.Posture;
import app.l2nx.highfive.movement.view.PostureChanged;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
class FakeDeathsTest {
    private final Player player = WorldTestObjects.player(1);
    private final int protection = PlayerConfig.PLAYER_FAKEDEATH_UP_PROTECTION;
    private final boolean standsUp = PlayerConfig.FAKE_DEATH_DAMAGE_STAND;

    @BeforeEach
    void setUp() {
        PlayerConfig.PLAYER_FAKEDEATH_UP_PROTECTION = 5;
        PlayerConfig.FAKE_DEATH_DAMAGE_STAND = true;
        when(player.getAI()).thenReturn(mock(PlayerAI.class));
        when(player.getStatus()).thenReturn(new PlayerStatus(player));
        // As the effect does when it is taken off.
        doAnswer(_ -> {
                    FakeDeaths.rise(player);
                    return null;
                })
                .when(player)
                .stopEffects(EffectType.FAKE_DEATH);
    }

    @AfterEach
    void tearDown() {
        PlayerConfig.PLAYER_FAKEDEATH_UP_PROTECTION = protection;
        PlayerConfig.FAKE_DEATH_DAMAGE_STAND = standsUp;
    }

    @Test
    void getUpWhenHurt_shouldBeSeenOnce_andSpareThePlayerUntilItAttacks() {
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<Replication> seen = mockStatic(Replication.class)) {
                FakeDeaths.lieDown(player);
                assertThat(FakeDeaths.isLying(player)).isTrue();

                FakeDeaths.getUpWhenHurt(player);
                FakeDeaths.getUpWhenHurt(player);

                assertThat(FakeDeaths.isLying(player)).isFalse();
                assertThat(FakeDeaths.isSpared(player)).isTrue();
                seen.verify(() -> Replication.emit(player, PostureChanged.of(player, Posture.GETS_UP)));
                seen.verify(() -> Replication.emit(player, new Revived(1)));
            }

            FakeDeaths.endSparing(player);

            assertThat(FakeDeaths.isSpared(player)).isFalse();
        });
    }

    @Test
    void getUpWhenHurt_shouldLeaveOneLying_whenTheServerIsSetSo() {
        PlayerConfig.FAKE_DEATH_DAMAGE_STAND = false;

        final boolean lying = WorldLoopExtension.callInPass(() -> {
            try (MockedStatic<Replication> _ = mockStatic(Replication.class)) {
                FakeDeaths.lieDown(player);
                FakeDeaths.getUpWhenHurt(player);
                return FakeDeaths.isLying(player);
            }
        });

        assertThat(lying).isTrue();
    }
}
