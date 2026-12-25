/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events.CaptureTheFlag;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDeath;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CtFTest {
    private final Set<Player> redTeam = field("RED_TEAM");
    private final Map<Player, Integer> scores = field("PLAYER_SCORES");

    @AfterEach
    void endTheMatch() {
        redTeam.clear();
        scores.clear();
        ReflectionTestUtils.setField(CtF.class, "PVP_WORLD", null);
    }

    @Test
    void onPlayerDeath_shouldReportTheKillToTheTeamWithOneMessage() {
        final CtF event = mock(CtF.class, CALLS_REAL_METHODS);
        doNothing().when(event).startQuestTimer(anyString(), anyLong(), any(), any());
        ReflectionTestUtils.setField(CtF.class, "PVP_WORLD", mock(InstanceWorld.class));
        final Player killer = player("Killer", Team.RED);
        final Player mate = player("Mate", Team.RED);
        final Player killed = player("Killed", Team.BLUE);
        redTeam.addAll(List.of(killer, mate));
        scores.put(killer, 0);

        WorldLoopExtension.runInPass(() -> event.onPlayerDeath(new OnCreatureDeath(killer, killed)));

        for (Player told : redTeam) {
            verify(told.getPort()).emitShared(any());
            verifyNoMoreInteractions(told.getPort());
        }
    }

    private static Player player(String name, Team team) {
        final Player player = mock(Player.class);
        when(player.getName()).thenReturn(name);
        WorldLoopExtension.runInPass(() -> Teams.set(player, team));
        when(player.isPlayer()).thenReturn(true);
        when(player.asPlayer()).thenReturn(player);
        final ClientPort port = mock(ClientPort.class);
        when(player.getPort()).thenReturn(port);
        return player;
    }

    @SuppressWarnings("unchecked")
    private static <T> T field(String name) {
        return (T) ReflectionTestUtils.getField(CtF.class, name);
    }
}
