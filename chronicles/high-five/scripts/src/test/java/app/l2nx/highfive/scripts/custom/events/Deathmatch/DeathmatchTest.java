/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events.Deathmatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDeath;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DeathmatchTest {
    /** The class looks up the arena while it is loaded. */
    @BeforeAll
    static void loadTheEvent() {
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneByName(anyString())).thenReturn(mock(ZoneType.class));
        try (MockedStatic<ZoneManager> bridge = mockStatic(ZoneManager.class)) {
            bridge.when(ZoneManager::getInstance).thenReturn(zones);
            ReflectionTestUtils.getField(Deathmatch.class, "PLAYER_SCORES");
        }
    }

    @SuppressWarnings("unchecked")
    private final Map<Player, Integer> scores =
            (Map<Player, Integer>) ReflectionTestUtils.getField(Deathmatch.class, "PLAYER_SCORES");

    private final Deathmatch event = mock(Deathmatch.class, CALLS_REAL_METHODS);
    private final Player killer = player();
    private final Player killed = player();

    @BeforeEach
    void beginTheMatch() {
        doNothing().when(event).startQuestTimer(anyString(), anyLong(), any(), any());
        ReflectionTestUtils.setField(Deathmatch.class, "PVP_WORLD", mock(InstanceWorld.class));
        scores.put(killer, 0);
        scores.put(killed, 0);
    }

    @AfterEach
    void endTheMatch() {
        scores.clear();
        ReflectionTestUtils.setField(Deathmatch.class, "PVP_WORLD", null);
    }

    @Test
    void onPlayerDeath_shouldCountTheKillOfAParticipant() {
        die(killer);

        assertThat(scores).isEqualTo(Map.of(killer, 1, killed, 0));
        verifyRaisedSoon();
    }

    @Test
    void onPlayerDeath_shouldRaiseTheDead_whenNoPlayerHasCausedTheDeath() {
        die(null);

        assertThat(scores).isEqualTo(Map.of(killer, 0, killed, 0));
        verifyRaisedSoon();
    }

    @Test
    void onPlayerDeath_shouldRaiseTheDead_whenTheKillerIsNotOfTheEvent() {
        die(player());

        assertThat(scores).isEqualTo(Map.of(killer, 0, killed, 0));
        verifyRaisedSoon();
    }

    private void die(Player attacker) {
        WorldLoopExtension.runInPass(() -> event.onPlayerDeath(new OnCreatureDeath(attacker, killed)));
    }

    private void verifyRaisedSoon() {
        verify(event).startQuestTimer("ResurrectPlayer", 10_000, null, killed);
    }

    private static Player player() {
        final Player player = mock(Player.class);
        when(player.isPlayer()).thenReturn(true);
        when(player.asPlayer()).thenReturn(player);
        return player;
    }
}
