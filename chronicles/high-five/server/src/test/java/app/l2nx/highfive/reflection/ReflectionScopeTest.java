/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.script.ScriptState;
import it.unimi.dsi.fastutil.ints.IntCollection;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class ReflectionScopeTest {
    private static final int REFLECTION = 5;
    private static final int DOOR = 23_140_101;

    private final Npc inside = mock(Npc.class);
    private final Instance reflection = mock(Instance.class);
    private final ReflectionScope<Object> scope =
            new ReflectionScope<>(null, 137, ScriptState.of(Object.class, Object::new));
    private MockedStatic<InstanceManager> manager;

    @BeforeEach
    void setUp() {
        when(inside.getInstanceId()).thenReturn(REFLECTION);
        final InstanceManager reflections = mock(InstanceManager.class);
        when(reflections.getInstance(REFLECTION)).thenReturn(reflection);
        manager = mockStatic(InstanceManager.class);
        manager.when(InstanceManager::getInstance).thenReturn(reflections);
    }

    @AfterEach
    void close() {
        manager.close();
    }

    @Test
    void players_shouldBeThoseWhoAreInTheGame() {
        final Player player = mock(Player.class);
        doAnswer(call -> call.<IntCollection>getArgument(0).addAll(IntList.of(7, 8)))
                .when(reflection)
                .collectPlayers(any());

        try (MockedStatic<World> world = mockStatic(World.class)) {
            world.when(() -> World.getPlayer(8)).thenReturn(player);

            assertThat(scope.players(inside)).isEqualTo(List.of(player));
        }
    }

    @Test
    void openDoor_shouldOpenAClosedOne_andNameOneThatIsNot() {
        final Door door = mock(Door.class);
        when(reflection.getDoor(DOOR)).thenReturn(door);

        try (MockedStatic<Doors> doors = mockStatic(Doors.class)) {
            scope.openDoor(inside, DOOR);
            doors.verify(() -> Doors.open(door));

            assertThatThrownBy(() -> scope.openDoor(inside, 1)).hasMessageContaining("No door 1");
        }
    }
}
