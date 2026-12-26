/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.mechanics.krateisCube.KrateiArena;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class KrateisCubeManagerTest {
    private final KrateisCubeManager entranceManager = mock(KrateisCubeManager.class, CALLS_REAL_METHODS);
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void openTheRegistrationForOnePlayer() {
        doNothing().when(entranceManager).showChatWindow(any(Player.class), anyString());
        final MockedStatic<SpawnTable> spawns = mockStatic(SpawnTable.class);
        statics.add(spawns);
        spawns.when(SpawnTable::getInstance).thenReturn(mock(SpawnTable.class));
        final MockedStatic<OlympiadManager> olympiad = mockStatic(OlympiadManager.class);
        statics.add(olympiad);
        olympiad.when(OlympiadManager::getInstance).thenReturn(mock(OlympiadManager.class));

        final KrateiArena arena = WorldLoopExtension.callInPass(() -> new KrateiArena(1, 0, 70, 75, 1, 1));
        final app.l2nx.highfive.managers.games.KrateisCubeManager cube =
                mock(app.l2nx.highfive.managers.games.KrateisCubeManager.class);
        when(cube.getArenaId(1)).thenReturn(arena);
        when(cube.isRegisterTime()).thenReturn(true);
        final MockedStatic<app.l2nx.highfive.managers.games.KrateisCubeManager> cubes =
                mockStatic(app.l2nx.highfive.managers.games.KrateisCubeManager.class);
        statics.add(cubes);
        cubes.when(app.l2nx.highfive.managers.games.KrateisCubeManager::getInstance)
                .thenReturn(cube);
    }

    @AfterEach
    void close() {
        statics.forEach(MockedStatic::close);
    }

    @Nested
    class Register {
        @Test
        void register_shouldSayThatTheArenaIsFull() {
            final Player late = player();
            register(player());

            register(late);

            verify(late).tell(MessageKey.YOU_CANNOT_REGISTER_BECAUSE_CAPACITY_HAS_BEEN_EXCEEDED);
            verify(entranceManager, never()).showChatWindow(eq(late), anyString());
        }

        @Test
        void register_shouldShowThatThePlayerIsRegisteredAlready_whenTheArenaIsFull() {
            final Player player = player();
            register(player);

            register(player);

            verify(entranceManager).showChatWindow(player, "data/html/krateisCube/32503-04.htm");
            verify(player, never()).tell(any(MessageKey.class));
        }

        private void register(Player player) {
            WorldLoopExtension.runInPass(() -> entranceManager.onBypassFeedback(player, "Register 1"));
        }
    }

    private static Player player() {
        final Player player = mock(Player.class);
        when(player.getInventory()).thenReturn(mock(PlayerInventory.class));
        when(player.getInventoryLimit()).thenReturn(80);
        when(player.getLevel()).thenReturn(70);
        return player;
    }
}
