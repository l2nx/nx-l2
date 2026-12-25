/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptState;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ReflectionScopeTest {
    private static final int REFLECTION = 5;
    private static final int DOOR = 23_140_101;

    private final Npc inside = mock(Npc.class);
    private final Instance reflection = mock(Instance.class);
    private final InstanceWorld world = mock(InstanceWorld.class);
    private final ReflectionScope<Object> scope = new ReflectionScope<>(137, ScriptState.of(Object.class, Object::new));
    private MockedStatic<InstanceManager> manager;

    @BeforeEach
    void setUp() {
        when(inside.getInstanceId()).thenReturn(REFLECTION);
        final InstanceManager reflections = mock(InstanceManager.class);
        when(reflections.getInstance(REFLECTION)).thenReturn(reflection);
        when(reflections.getWorld(REFLECTION)).thenReturn(world);
        manager = mockStatic(InstanceManager.class);
        manager.when(InstanceManager::getInstance).thenReturn(reflections);
    }

    @AfterEach
    void close() {
        manager.close();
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

    @Test
    void closeDoor_shouldCloseAnOpenOne_andNameOneThatIsNot() {
        final Door door = mock(Door.class);
        when(door.isOpen()).thenReturn(true);
        when(reflection.getDoor(DOOR)).thenReturn(door);

        try (MockedStatic<Doors> doors = mockStatic(Doors.class)) {
            scope.closeDoor(inside, DOOR);
            doors.verify(() -> Doors.close(door));

            assertThatThrownBy(() -> scope.closeDoor(inside, 1)).hasMessageContaining("No door 1");
        }
    }

    @Test
    void enterTogether_shouldLeadWhoComesBack_whereTheOthersAreByNow() {
        final ReflectionScope<AtomicInteger> rooms =
                new ReflectionScope<>(137, ScriptState.of(AtomicInteger.class, AtomicInteger::new));
        final Player player = mock(Player.class);
        when(world.getTemplateId()).thenReturn(137);
        when(world.getInstanceId()).thenReturn(REFLECTION);
        when(reflection.getTemplateId()).thenReturn(137);
        when(reflection.getEnterLocs()).thenReturn(List.of());
        when(InstanceManager.getInstance().getPlayerWorld(player)).thenReturn(world);
        final Life life = Lives.begin();
        when(InstanceManager.getInstance().lifeOf(REFLECTION)).thenReturn(life);

        final EntryOutcome outcome = WorldLoopExtension.callInPass(() -> {
            rooms.of(inside).set(4);
            return rooms.enterTogether(player, List.of(player), room -> new Location(room.get(), 0, 0), _ -> false);
        });

        assertThat(outcome).isEqualTo(EntryOutcome.RETURNED);
        verify(player).teleToLocation(new Location(4, 0, 0), REFLECTION, 0);
    }

    /** It may be a member of another one too. */
    @ParameterizedTest(name = "of this template: {0}")
    @ValueSource(booleans = {true, false})
    void leave_shouldTakeThePlayerOffTheReflectionItIsIn(boolean ofThisTemplate) {
        final Player player = mock(Player.class);
        final InstanceWorld other = mock(InstanceWorld.class);
        when(player.getInstanceId()).thenReturn(REFLECTION);
        when(reflection.getTemplateId()).thenReturn(ofThisTemplate ? 137 : 138);
        when(InstanceManager.getInstance().getPlayerWorld(player)).thenReturn(other);
        final Location outside = new Location(1, 2, 3);

        scope.leave(player, outside);

        verify(world, times(ofThisTemplate ? 1 : 0)).removeAllowed(player);
        verify(other, never()).removeAllowed(player);
        verify(player).teleToLocation(outside, 0, 0);
    }
}
